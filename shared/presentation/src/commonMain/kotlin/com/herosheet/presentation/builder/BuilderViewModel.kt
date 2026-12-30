package com.herosheet.presentation.builder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.core.AppResult
import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.CharacterSheet
import com.herosheet.domain.engine.ChoiceInfo
import com.herosheet.domain.engine.ChoiceOption
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.BackgroundDef
import com.herosheet.domain.model.CharacterProfile
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.EquipmentChoice
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.repository.PackRepository
import com.herosheet.domain.settings.ContentLanguage
import com.herosheet.domain.usecase.AbilityScoreRules
import com.herosheet.domain.usecase.ApplyChoice
import com.herosheet.domain.usecase.CharacterDraft
import com.herosheet.domain.usecase.CreateCharacter
import com.herosheet.domain.usecase.toProvisional
import com.herosheet.presentation.i18n.Strings
import com.herosheet.presentation.i18n.UiText
import com.herosheet.presentation.i18n.engineText
import com.herosheet.presentation.i18n.toUiText
import com.herosheet.presentation.i18n.uiText
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Placeholder species / background id while the Class step computes the class on its own. */
private const val NOT_CHOSEN = "builder:not-chosen"

enum class BuilderStep {
    CLASS,
    SPECIES,
    BACKGROUND,
    ABILITIES,
    CHOICES,
    EQUIPMENT,
    DETAILS,
    ;

    fun title(strings: Strings): String = strings.builderStep(this)
}

data class EquipmentChoiceUi(
    val key: String,
    val owner: String,
    val options: List<UiText>,
    val selected: Int,
)

data class ScoreRow(
    val ability: Ability,
    val score: Int,
)

data class BuilderUiState(
    val step: BuilderStep = BuilderStep.CLASS,
    // The draft starts on Standard Array, so it must also start with the array's scores: otherwise the method looks
    // selected while the step has nothing to show and Next stays blocked.
    val draft: CharacterDraft = CharacterDraft(scores = AbilityScoreRules.defaultScores(AbilityMethod.STANDARD_ARRAY)),
    val classes: List<ChoiceOption> = emptyList(),
    val species: List<ChoiceOption> = emptyList(),
    val backgrounds: List<ChoiceOption> = emptyList(),
    /** The background's own choices (its ability score increase). */
    val backgroundChoices: List<ChoiceInfo> = emptyList(),
    /** Subclass choices of the chosen class (classes that pick a subclass at level 1); shown on the Class step. */
    val classChoices: List<ChoiceInfo> = emptyList(),
    /** Class, species and feat choices. */
    val otherChoices: List<ChoiceInfo> = emptyList(),
    val equipment: List<EquipmentChoiceUi> = emptyList(),
    val pointBuyRemaining: Int? = null,
    /** Per step: null = valid, otherwise what is missing. */
    val stepErrors: Map<BuilderStep, UiText?> = emptyMap(),
    val message: UiText? = null,
    val saving: Boolean = false,
    val createdId: String? = null,
    /** Loaded content, to show the description of an option before picking it. */
    val index: ContentIndex = ContentIndex.EMPTY,
) {
    val canAdvance: Boolean get() = stepErrors[step] == null

    /** What is missing on the current step, or null. */
    val currentError: UiText? get() = stepErrors[step]

    val scoreRows: List<ScoreRow>
        get() = Ability.entries.map { ScoreRow(it, draft.scores[it] ?: 10) }
}

@Inject
class BuilderViewModel(
    private val content: ContentRepository,
    private val packs: PackRepository,
    private val characters: CharacterRepository,
    private val createCharacter: CreateCharacter,
    private val applyChoice: ApplyChoice,
    private val language: ContentLanguage = ContentLanguage(),
) : ViewModel() {
    private val mutable = MutableStateFlow(BuilderUiState())
    val state: StateFlow<BuilderUiState> = mutable

    private var index: ContentIndex = ContentIndex.EMPTY
    private var packIds: List<String> = emptyList()

    init {
        // Loads the content, and again in the new language when the UI language changes (ADR-030); the draft keeps ids.
        viewModelScope.launch { language.current.collect { loadContent() } }
    }

    private suspend fun loadContent() {
        packIds = packs.enabledPackIds()
        index = content.loadIndex(packIds)
        val sorted = { list: List<com.herosheet.domain.model.Entity> ->
            list.sortedBy { it.name }.map { ChoiceOption(it.id, it.name) }
        }
        mutable.update {
            it.copy(
                classes = sorted(index.all<ClassDef>()),
                species = sorted(index.all<SpeciesDef>()),
                backgrounds = sorted(index.all<BackgroundDef>()),
                index = index,
            )
        }
        refresh()
    }

    fun selectClass(id: String) = edit { it.copy(classId = id, choices = emptyMap(), equipment = emptyMap()) }

    fun selectSpecies(id: String) = edit { it.copy(speciesId = id, choices = classChoicesOf(it)) }

    fun selectBackground(id: String) =
        edit {
            it.copy(
                backgroundId = id,
                choices = classChoicesOf(it),
                equipment = it.equipment.filterKeys { k -> !k.startsWith("background") },
            )
        }

    fun setMethod(method: AbilityMethod) =
        edit { d ->
            // A roll belongs to the draft: switching methods and back to Rolled restores it instead of allowing a new one.
            val scores =
                if (method == AbilityMethod.ROLLED && d.rolledValues.isNotEmpty()) {
                    Ability.entries.zip(d.rolledValues).toMap()
                } else {
                    AbilityScoreRules.defaultScores(method)
                }
            d.copy(method = method, scores = scores)
        }

    /** Standard Array and Rolled: taking a value another ability holds swaps the two. Other methods just set it. */
    fun setScore(ability: Ability, value: Int) =
        edit { d ->
            val scores = d.scores.toMutableMap()
            if (d.method == AbilityMethod.STANDARD_ARRAY || d.method == AbilityMethod.ROLLED) {
                scores.entries.firstOrNull { it.key != ability && it.value == value }?.let { other ->
                    scores[other.key] =
                        scores[ability] ?: 10
                }
            }
            scores[ability] = value
            d.copy(scores = scores)
        }

    /**
     * Rolls 4d6-drop-lowest six times. The results are placed highest first (STR, DEX, ...) and can then only be
     * rearranged between abilities, never edited. One roll per character: once rolled, this does nothing.
     */
    fun rollScores() = rollScoresWith(Random.Default)

    internal fun rollScoresWith(random: Random) {
        if (mutable.value.draft.rolledValues
                .isNotEmpty()
        ) {
            return
        }
        edit { d ->
            val rolled = List(Ability.entries.size) { AbilityScoreRules.roll4d6DropLowest(random) }.sortedDescending()
            d.copy(method = AbilityMethod.ROLLED, rolledValues = rolled, scores = Ability.entries.zip(rolled).toMap())
        }
    }

    /** Point Buy +/-: ignored when it would leave 8..15 or overspend the budget. */
    fun adjustPointBuy(ability: Ability, delta: Int) {
        val d = mutable.value.draft
        val next = (d.scores[ability] ?: AbilityScoreRules.POINT_BUY_MIN) + delta
        if (next !in AbilityScoreRules.POINT_BUY_MIN..AbilityScoreRules.POINT_BUY_MAX) return
        val total = AbilityScoreRules.pointBuyTotal(d.scores + (ability to next)) ?: return
        if (total > AbilityScoreRules.POINT_BUY_BUDGET) return
        setScore(ability, next)
    }

    fun setChoice(key: String, picks: List<String>) =
        edit { d ->
            val provisional = d.toProvisional("draft", packIds)
            if (provisional == null) d else d.copy(choices = applyChoice(provisional, key, picks).build.choices)
        }

    fun setEquipment(key: String, option: Int) = edit { it.copy(equipment = it.equipment + (key to option)) }

    fun setName(name: String) = edit { it.copy(name = name) }

    fun setProfile(profile: CharacterProfile) = edit { it.copy(profile = profile) }

    fun setAlignment(text: String) = edit { it.copy(profile = it.profile.copy(alignment = text)) }

    fun setPersonality(text: String) = edit { it.copy(profile = it.profile.copy(personality = text)) }

    fun setBackstory(text: String) = edit { it.copy(profile = it.profile.copy(backstory = text)) }

    fun goTo(step: BuilderStep) = mutable.update { it.copy(step = step) }

    fun next() {
        val s = mutable.value
        if (!s.canAdvance) {
            mutable.update { it.copy(message = s.stepErrors[s.step]) }
            return
        }
        BuilderStep.entries.getOrNull(s.step.ordinal + 1)?.let { n ->
            mutable.update { it.copy(step = n, message = null) }
        }
    }

    fun back() {
        BuilderStep.entries.getOrNull(mutable.value.step.ordinal - 1)?.let { p ->
            mutable.update { it.copy(step = p, message = null) }
        }
    }

    fun clearMessage() = mutable.update { it.copy(message = null) }

    /**
     * Called once the screen has navigated to the created character. Starts a fresh draft, so the next
     * "New character" does not jump straight back to that character (the view model outlives the screen on Android).
     */
    fun consumeCreated() {
        mutable.update { BuilderUiState(classes = it.classes, species = it.species, backgrounds = it.backgrounds) }
        viewModelScope.launch { refresh() }
    }

    fun finish() {
        val s = mutable.value
        s.stepErrors.entries.firstOrNull { it.value != null }?.let { (step, error) ->
            mutable.update { it.copy(step = step, message = error) }
            return
        }
        mutable.update { it.copy(saving = true) }
        viewModelScope.launch {
            when (val result = createCharacter(s.draft, packIds)) {
                is AppResult.Success -> {
                    characters.save(result.value)
                    mutable.update { it.copy(saving = false, createdId = result.value.id) }
                }
                is AppResult.Failure -> mutable.update { it.copy(saving = false, message = result.error.toUiText()) }
            }
        }
    }

    /** The subclass picked on the Class step survives a later change of species or background. */
    private fun classChoicesOf(draft: CharacterDraft): Map<String, List<String>> {
        val keys =
            mutable.value.classChoices
                .map { it.key }
                .toSet()
        return draft.choices.filterKeys { it in keys }
    }

    private fun edit(change: (CharacterDraft) -> CharacterDraft) {
        mutable.update { it.copy(draft = change(it.draft), message = null) }
        viewModelScope.launch { refresh() }
    }

    private fun refresh() {
        val draft = mutable.value.draft
        val provisional = draft.toProvisional("draft", packIds)
        val sheet: CharacterSheet? = provisional?.let { CharacterEngine(index).compute(it) }
        // The subclass is picked on the Class step, before species and background exist: compute the class alone, with
        // placeholders the engine reports as unresolved and otherwise ignores.
        val classSheet =
            sheet ?: draft.classId?.let {
                draft
                    .copy(speciesId = draft.speciesId ?: NOT_CHOSEN, backgroundId = draft.backgroundId ?: NOT_CHOSEN)
                    .toProvisional("draft", packIds)
                    ?.let { c -> CharacterEngine(index).compute(c) }
            }
        val classChoices = classSheet?.choices.orEmpty().filter { it.kind == "subclass" }
        val classKeys = classChoices.map { it.key }.toSet()
        val classPending = classSheet?.pendingChoices.orEmpty().filter { it.key in classKeys }
        val bgId = draft.backgroundId
        val (bgChoices, others) =
            sheet?.choices.orEmpty().filter { it.key !in classKeys }.partition {
                bgId != null &&
                    it.key.startsWith("$bgId#")
            }
        val pending = sheet?.pendingChoices.orEmpty().filter { it.key !in classKeys }
        val bgPending = pending.filter { bgId != null && it.key.startsWith("$bgId#") }
        val otherPending = pending - bgPending.toSet()

        val cls = draft.classId?.let { index.find<ClassDef>(it) }
        val bg = bgId?.let { index.find<BackgroundDef>(it) }
        val equipment =
            equipmentUi("class", cls?.name.orEmpty(), cls?.startingEquipment.orEmpty(), draft) +
                equipmentUi("background", bg?.name.orEmpty(), bg?.startingEquipment.orEmpty(), draft)

        val errors =
            mapOf(
                BuilderStep.CLASS to
                    when {
                        draft.classId == null -> uiText("chooseClass") { it.chooseClass }
                        classPending.isNotEmpty() -> needsDecision(classPending.map { it.prompt })
                        else -> null
                    },
                BuilderStep.SPECIES to
                    if (draft.speciesId == null) uiText("chooseSpecies") { it.chooseSpecies } else null,
                BuilderStep.BACKGROUND to
                    when {
                        draft.backgroundId == null -> uiText("chooseBackground") { it.chooseBackground }
                        bgPending.isNotEmpty() -> needsDecision(bgPending.map { it.prompt })
                        else -> null
                    },
                BuilderStep.ABILITIES to
                    AbilityScoreRules.problem(draft.method, draft.scores, draft.rolledValues)?.let { p ->
                        uiText("ability:$p") { it.abilityProblem(p) }
                    },
                BuilderStep.CHOICES to
                    if (otherPending.isNotEmpty()) {
                        needsDecision(otherPending.map { it.prompt })
                    } else {
                        null
                    },
                BuilderStep.EQUIPMENT to null,
                BuilderStep.DETAILS to if (draft.name.isBlank()) uiText("giveName") { it.giveName } else null,
            )
        mutable.update {
            it.copy(
                backgroundChoices = bgChoices,
                classChoices = classChoices,
                otherChoices = others,
                equipment = equipment,
                pointBuyRemaining =
                    if (draft.method == AbilityMethod.POINT_BUY) {
                        AbilityScoreRules.pointBuyTotal(draft.scores)?.let { t ->
                            AbilityScoreRules.POINT_BUY_BUDGET - t
                        }
                    } else {
                        null
                    },
                stepErrors = errors,
            )
        }
    }

    private fun equipmentUi(
        prefix: String,
        owner: String,
        choices: List<EquipmentChoice>,
        draft: CharacterDraft,
    ): List<EquipmentChoiceUi> =
        choices.mapIndexed { i, choice ->
            val key = "$prefix:$i"
            EquipmentChoiceUi(
                key = key,
                owner = owner,
                options =
                    choice.options.map { o ->
                        val items =
                            o.items.map { item ->
                                val name = index[item.id]?.name ?: item.id.substringAfterLast('/')
                                if (item.qty > 1) "$name ×${item.qty}" else name
                            }
                        uiText("equipment:${o.label}:$items:${o.gold}") { s ->
                            val parts = items + listOfNotNull(o.gold?.let { "$it ${s.coinAbbr("gp")}" })
                            "${o.label}: ${parts.joinToString().ifEmpty { s.nothing }}"
                        }
                    },
                selected = draft.equipment[key] ?: 0,
            )
        }
}

private fun needsDecision(prompts: List<String>): UiText =
    uiText("needsDecision:$prompts") { s -> s.needsDecision(prompts.joinToString { s.engineText(it) }) }
