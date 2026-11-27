package com.herosheet.domain.usecase

import com.herosheet.core.AppError
import com.herosheet.core.AppResult
import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.CharacterSheet
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.BackgroundDef
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.CharacterProfile
import com.herosheet.domain.model.CharacterState
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.Currency
import com.herosheet.domain.model.EquipmentChoice
import com.herosheet.domain.model.Hp
import com.herosheet.domain.model.InventoryEntry
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.repository.ContentRepository
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Everything the Character Builder collects. */
data class CharacterDraft(
    val name: String = "",
    val classId: String? = null,
    val speciesId: String? = null,
    val backgroundId: String? = null,
    val method: AbilityMethod = AbilityMethod.STANDARD_ARRAY,
    val scores: Map<Ability, Int> = emptyMap(),
    /** Rolled method: the six results of 4d6-drop-lowest; [scores] must use exactly these values. */
    val rolledValues: List<Int> = emptyList(),
    /** Keys as in [com.herosheet.domain.model.CharacterBuild.choices]. */
    val choices: Map<String, List<String>> = emptyMap(),
    /** Chosen option index per starting-equipment choice, key `class:<i>` / `background:<i>`. */
    val equipment: Map<String, Int> = emptyMap(),
    val profile: CharacterProfile = CharacterProfile(),
)

@OptIn(ExperimentalUuidApi::class)
fun newCharacterId(): String = Uuid.random().toString()

/** Builds the stored [Character] for a draft, with starting HP, equipment and gold. */
class CreateCharacter(
    private val content: ContentRepository,
    private val newId: () -> String = ::newCharacterId,
) {
    suspend operator fun invoke(draft: CharacterDraft, packs: List<String>): AppResult<Character> {
        if (draft.name.isBlank()) return fail("Give the character a name.", ErrorCodes.NAME_MISSING)
        val classId = draft.classId ?: return fail("Choose a class.", ErrorCodes.CLASS_MISSING)
        val speciesId = draft.speciesId ?: return fail("Choose a species.", ErrorCodes.SPECIES_MISSING)
        val backgroundId = draft.backgroundId ?: return fail("Choose a background.", ErrorCodes.BACKGROUND_MISSING)
        AbilityScoreRules.validate(draft.method, draft.scores, draft.rolledValues)?.let { return fail(it) }

        val index = content.loadIndex(packs)
        val cls =
            index.find<ClassDef>(classId)
                ?: return fail("Unknown class $classId.", ErrorCodes.CONTENT_MISSING, listOf(classId))
        val background = index.find<BackgroundDef>(backgroundId)
        val species = index.find<SpeciesDef>(speciesId)
        if (background == null ||
            species == null
        ) {
            return fail(
                "Unknown species or background.",
                ErrorCodes.CONTENT_MISSING,
                listOf(
                    if (species ==
                        null
                    ) {
                        speciesId
                    } else {
                        backgroundId
                    },
                ),
            )
        }

        val inventory = mutableListOf<InventoryEntry>()
        var gold = 0

        fun pick(prefix: String, choices: List<EquipmentChoice>) {
            choices.forEachIndexed { i, choice ->
                val option = choice.options.getOrNull(draft.equipment["$prefix:$i"] ?: 0) ?: return@forEachIndexed
                gold += option.gold ?: 0
                for (item in option.items) {
                    val def = index[item.id]
                    inventory +=
                        InventoryEntry(
                            id = def?.id?.takeIf { it.contains(":item/") },
                            name = def?.name ?: item.id,
                            qty = item.qty,
                        )
                }
            }
        }
        pick("class", cls.startingEquipment)
        pick("background", background.startingEquipment)
        // Wear the first armor and shield found; weapons are carried unequipped (Actions are not derived from them yet).
        var armorWorn = false
        var shieldWorn = false
        val worn =
            inventory.map { e ->
                val item = e.id?.let { index[it] as? ItemDef }
                when {
                    item?.category == "armor" && !armorWorn -> e.copy(equipped = true).also { armorWorn = true }
                    item?.category == "shield" && !shieldWorn -> e.copy(equipped = true).also { shieldWorn = true }
                    else -> e
                }
            }

        val character =
            Character(
                id = newId(),
                name = draft.name.trim(),
                ruleset = Ruleset.RULES_2024,
                packs = packs,
                build =
                    CharacterBuild(
                        abilityScores = AbilityScoresBuild(draft.method, draft.scores),
                        speciesId = speciesId,
                        backgroundId = backgroundId,
                        classes = listOf(ClassLevel(classId = classId, level = 1)),
                        choices = draft.choices,
                    ),
                state = CharacterState(inventory = worn, currency = Currency(gp = gold)),
                profile = draft.profile,
            )
        val sheet = CharacterEngine(index).compute(character)
        if (sheet.pendingChoices.isNotEmpty()) {
            val prompts = sheet.pendingChoices.joinToString { it.prompt }
            return fail("Needs decision: $prompts", ErrorCodes.NEEDS_DECISION, listOf(prompts))
        }
        return AppResult.Success(character.copy(state = character.state.copy(hp = Hp(current = sheet.hpMax))))
    }

    private fun fail(message: String, code: String? = null, args: List<String> = emptyList()) =
        AppResult.Failure(AppError(message, code = code, args = args))
}

class DuplicateCharacter(
    private val newId: () -> String = ::newCharacterId,
) {
    operator fun invoke(character: Character): Character =
        character.copy(id = newId(), name = "${character.name} (copy)")
}

/**
 * Adds one level in an existing class or starts a new one (multiclass). [hpRoll] null = take the average.
 * Choices created by the new level (subclass, feats, ...) show up as pending choices afterwards.
 */
class LevelUp(
    private val content: ContentRepository,
) {
    suspend operator fun invoke(character: Character, classId: String, hpRoll: Int? = null): AppResult<Character> {
        val index = content.loadIndex(character.packs)
        val engine = CharacterEngine(index)
        val before = engine.compute(character)
        val classes = character.build.classes
        if (classes.sumOf { it.level } >=
            MAX_LEVEL
        ) {
            return AppResult.Failure(
                AppError("Already at level $MAX_LEVEL.", code = ErrorCodes.MAX_LEVEL, args = listOf("$MAX_LEVEL")),
            )
        }
        val cls =
            index.find<ClassDef>(classId)
                ?: return AppResult.Failure(
                    AppError("Unknown class $classId.", code = ErrorCodes.CONTENT_MISSING, args = listOf(classId)),
                )

        val existing = classes.indexOfFirst { it.classId == classId }
        if (existing < 0) {
            val unmet =
                (classes.map { it.classId } + classId).mapNotNull { id ->
                    index.find<ClassDef>(id)?.let { c -> unmetRequirement(c, before) }
                }
            if (unmet.isNotEmpty()) {
                return AppResult.Failure(
                    AppError(
                        "Multiclass requirements: ${unmet.joinToString { it.replace("|", " ") }}",
                        code = ErrorCodes.MULTICLASS_REQUIREMENTS,
                        args = unmet,
                    ),
                )
            }
        }
        val die = cls.hitDie
        if (hpRoll != null &&
            hpRoll !in 1..die
        ) {
            return AppResult.Failure(
                AppError(
                    "A d$die roll must be between 1 and $die.",
                    code = ErrorCodes.HP_ROLL_RANGE,
                    args = listOf("$die"),
                ),
            )
        }

        val current = classes.getOrNull(existing)
        val newLevel = (current?.level ?: 0) + 1
        val average = die / 2 + 1
        val rolls = (
            current?.hpRolls.orEmpty() +
                List(maxOf(0, newLevel - 1 - (current?.hpRolls?.size ?: 0))) { average }
        )
        val updatedClass =
            (current ?: ClassLevel(classId, level = 0)).copy(
                level = newLevel,
                hpRolls =
                    rolls + (hpRoll ?: average),
            )
        val newClasses =
            if (existing >=
                0
            ) {
                classes.mapIndexed { i, c -> if (i == existing) updatedClass else c }
            } else {
                classes + updatedClass
            }
        val leveled = character.copy(build = character.build.copy(classes = newClasses))

        val after = engine.compute(leveled)
        val gained = after.hpMax - before.hpMax
        return AppResult.Success(
            leveled.copy(
                state =
                    leveled.state.copy(
                        hp =
                            leveled.state.hp.copy(
                                current =
                                    leveled.state.hp.current + gained,
                            ),
                    ),
            ),
        )
    }

    private fun unmetRequirement(cls: ClassDef, sheet: CharacterSheet): String? {
        val missing =
            cls.multiclass?.requirements.orEmpty().filter { (ab, min) ->
                (sheet.abilityScores[ab] ?: 0) < min
            }
        return if (missing.isEmpty()) {
            null
        } else {
            // Structured so the UI can translate it: "Wizard|int|13|str|13" (ErrorCodes.MULTICLASS_REQUIREMENTS).
            (listOf(cls.name) + missing.entries.flatMap { listOf(it.key.id, "${it.value}") }).joinToString("|")
        }
    }

    private companion object {
        const val MAX_LEVEL = 20
    }
}

/** Stores the prepared spells and known cantrips (level 0) of a character, checking the class limits. */
class PrepareSpells(
    private val content: ContentRepository,
) {
    suspend operator fun invoke(character: Character, spellIds: List<String>): AppResult<Character> {
        val index = content.loadIndex(character.packs)
        val sheet = CharacterEngine(index).compute(character)
        if (sheet.spellcasting.isEmpty()) {
            return AppResult.Failure(
                AppError("This character does not cast spells.", code = ErrorCodes.NOT_A_CASTER),
            )
        }
        val ids = spellIds.distinct().filterNot { it in sheet.alwaysPrepared }
        val spells =
            ids.map {
                index.find<SpellDef>(it)
                    ?: return AppResult.Failure(
                        AppError("Unknown spell", it, code = ErrorCodes.CONTENT_MISSING, args = listOf(it)),
                    )
            }

        val maxLevel = maxOf(sheet.spellSlots.size, sheet.pactSlots?.slotLevel ?: 0)
        spells.firstOrNull { it.level > maxLevel }?.let {
            return AppResult.Failure(
                AppError(
                    "${it.name} is level ${it.level}; you only have level $maxLevel slots.",
                    it.id,
                    code = ErrorCodes.SPELL_LEVEL_TOO_HIGH,
                    args = listOf(it.name, "${it.level}", "$maxLevel"),
                ),
            )
        }
        val lists =
            sheet.spellcasting
                .mapNotNull { sc -> sc.spellList }
                .mapNotNull { index.find<com.herosheet.domain.model.SpellListDef>(it) }
                .flatMap { it.spells }
                .toSet()
        spells.firstOrNull { it.id !in lists }?.let {
            return AppResult.Failure(
                AppError(
                    "${it.name} is not on your class spell list.",
                    it.id,
                    code = ErrorCodes.SPELL_NOT_ON_LIST,
                    args = listOf(it.name),
                ),
            )
        }
        val casters =
            sheet.spellcasting.map { sc ->
                CasterLimit(
                    classId = sc.classId,
                    spellList =
                        sc.spellList
                            ?.let {
                                index.find<com.herosheet.domain.model.SpellListDef>(
                                    it,
                                )
                            }?.spells
                            ?.toSet()
                            .orEmpty(),
                    cantrips = sc.cantripsKnown ?: 0,
                    prepared = sc.spellsPrepared,
                )
            }
        SpellSelectionRules.violationError(spells.map { PickedSpell(it.id, it.level) }, casters)?.let {
            return AppResult.Failure(it)
        }
        return AppResult.Success(character.copy(state = character.state.copy(preparedSpells = ids)))
    }
}

/** The draft as a character the engine can compute (for live previews); null until class, species and background are set. */
fun CharacterDraft.toProvisional(id: String, packs: List<String>): Character? {
    val cls = classId ?: return null
    val species = speciesId ?: return null
    val background = backgroundId ?: return null
    return Character(
        id = id,
        name = name,
        ruleset = Ruleset.RULES_2024,
        packs = packs,
        build =
            CharacterBuild(
                abilityScores = AbilityScoresBuild(method, Ability.entries.associateWith { scores[it] ?: 10 }),
                speciesId = species,
                backgroundId = background,
                classes = listOf(ClassLevel(classId = cls, level = 1)),
                choices = choices,
            ),
    )
}
