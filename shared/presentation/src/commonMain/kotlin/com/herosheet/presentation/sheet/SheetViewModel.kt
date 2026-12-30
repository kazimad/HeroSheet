package com.herosheet.presentation.sheet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.core.AppResult
import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.engine.CharacterSheet
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.formula.FormulaException
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.CoinUnit
import com.herosheet.domain.model.InventoryEntry
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.settings.ContentLanguage
import com.herosheet.domain.usecase.ApplyChoice
import com.herosheet.domain.usecase.ChangeHp
import com.herosheet.domain.usecase.HitDieRoll
import com.herosheet.domain.usecase.LevelUp
import com.herosheet.domain.usecase.PrepareSpells
import com.herosheet.domain.usecase.SetTempHp
import com.herosheet.domain.usecase.SpendResource
import com.herosheet.domain.usecase.TakeLongRest
import com.herosheet.domain.usecase.TakeShortRest
import com.herosheet.presentation.i18n.Strings
import com.herosheet.presentation.i18n.UiText
import com.herosheet.presentation.i18n.toUiText
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.OptionalBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** Hit Dice rolled in an open Short Rest dialog; nothing is saved until the rest is finished. */
data class ShortRestDraft(
    val rolls: List<HitDieRoll> = emptyList(),
)

data class AttackLine(
    val name: String,
    val toHit: Int,
    val damage: String,
    val note: String? = null,
)

data class SheetUiState(
    val loading: Boolean = true,
    val character: Character? = null,
    val sheet: CharacterSheet? = null,
    val index: ContentIndex = ContentIndex.EMPTY,
    val shortRest: ShortRestDraft? = null,
    val message: UiText? = null,
    val notFound: Boolean = false,
) {
    /** Hit Dice still available per die size, counting the ones rolled in the open Short Rest. */
    fun hitDiceLeft(): Map<Int, Int> {
        val c = character ?: return emptyMap()
        val s = sheet ?: return emptyMap()
        return s.hitDice.mapValues { (die, total) ->
            total - (c.state.hitDiceUsed["d$die"] ?: 0) - (shortRest?.rolls?.count { it.die == die } ?: 0)
        }
    }

    /** Weapon attacks of the carried weapons plus Unarmed Strike. Only what the content states is used. */
    fun attacks(strings: Strings): List<AttackLine> {
        val c = character ?: return emptyList()
        val s = sheet ?: return emptyList()
        val str = s.abilityMods.getValue(Ability.STR)
        val dex = s.abilityMods.getValue(Ability.DEX)
        val weaponProfs = s.proficiencies["weapon"].orEmpty()

        fun typed(type: String) = strings.damageType(type).replaceFirstChar { it.uppercase() }
        // Natural weapons and other attacks from features; a form of Unarmed Strike replaces the plain one.
        val lines = mutableListOf<AttackLine>()
        if (s.attacks.none { it.unarmed }) {
            lines +=
                AttackLine(
                    strings.unarmedStrike,
                    str + s.proficiencyBonus + s.attackModifier,
                    "${maxOf(0, 1 + str + s.damageModifier)} ${typed("bludgeoning")}",
                )
        }
        s.attacks.forEach { a ->
            lines +=
                AttackLine(
                    name = a.name,
                    toHit = a.toHit,
                    damage = "${strings.dice(
                        "${a.count}d${a.die}",
                    )}${signedBonus(a.damageBonus)} ${typed(a.damageType)}",
                    note = if (a.unarmed) strings.unarmedStrike else null,
                )
        }
        for (entry in c.state.inventory) {
            val item = entry.id?.let { index[it] as? ItemDef } ?: continue
            val w = item.weapon ?: continue
            val mod =
                when {
                    w.range == "ranged" -> dex
                    "finesse" in w.properties -> maxOf(str, dex)
                    else -> str
                }
            val proficient = index.isProficientWith(weaponProfs, item)
            val dmg = w.damage
            val bonus = mod + s.damageModifier
            val typeName =
                dmg
                    ?.type
                    ?.let { strings.damageType(it) }
                    .orEmpty()
                    .replaceFirstChar { it.uppercase() }
            lines +=
                AttackLine(
                    name = item.name,
                    toHit =
                        mod + (if (proficient) s.proficiencyBonus else 0) + s.attackModifier +
                            if (w.range == "ranged") s.rangedAttackModifier else 0,
                    damage =
                        if (dmg ==
                            null
                        ) {
                            ""
                        } else {
                            "${strings.dice(dmg.dice)}${signedBonus(bonus)} $typeName"
                        },
                    note = w.versatile?.let { strings.versatile(strings.dice(it)) },
                )
        }
        return lines
    }

    private fun signedBonus(bonus: Int) =
        when {
            bonus > 0 -> " + $bonus"
            bonus < 0 -> " - ${-bonus}"
            else -> ""
        }

    fun nameOf(id: String): String = index[id]?.name ?: id.substringAfterLast('/').replace('-', ' ')
}

@AssistedInject
class SheetViewModel(
    @Assisted private val characterId: String,
    private val characters: CharacterRepository,
    private val content: ContentRepository,
    private val applyChoice: ApplyChoice,
    private val changeHp: ChangeHp,
    private val setTempHp: SetTempHp,
    private val spendResource: SpendResource,
    private val takeShortRest: TakeShortRest,
    private val takeLongRest: TakeLongRest,
    private val levelUp: LevelUp,
    private val prepareSpells: PrepareSpells,
    @OptionalBinding private val random: Random = Random.Default,
    language: ContentLanguage = ContentLanguage(),
) : ViewModel() {
    /** The character is known only when a sheet opens, so screens make the view model through this factory. */
    @AssistedFactory
    fun interface Factory {
        fun create(characterId: String): SheetViewModel
    }

    private val mutable = MutableStateFlow(SheetUiState())
    val state: StateFlow<SheetUiState> = mutable
    private val lock = Mutex()

    init {
        reload()
        // Content text follows the UI language (ADR-030): rebuild the sheet in the new language.
        viewModelScope.launch { language.current.drop(1).collect { reload() } }
    }

    /**
     * Re-reads the character from storage. The screen calls this every time it is shown: on Android the view model
     * outlives the screen, so the copy in memory may be stale or the character may have been deleted meanwhile.
     */
    fun reload() {
        viewModelScope.launch {
            lock.withLock {
                val c = characters.get(characterId)
                if (c == null) markDeleted() else publish(c, save = false)
            }
        }
    }

    private fun markDeleted() =
        mutable.update { it.copy(loading = false, notFound = true, character = null, sheet = null) }

    // --- Main tab ---

    fun damage(amount: Int) = hp(-amount)

    fun heal(amount: Int) = hp(amount)

    private fun hp(delta: Int) = mutate { c, s -> changeHp(c, delta, s.hpMax) }

    fun setTempHp(value: Int) = mutate { c, _ -> setTempHp(c, value) }

    fun setDeathSaves(success: Int, failure: Int) =
        mutate { c, _ ->
            c.copy(
                state =
                    c.state.copy(
                        deathSaves =
                            com.herosheet.domain.model
                                .DeathSaves(success.coerceIn(0, 3), failure.coerceIn(0, 3)),
                    ),
            )
        }

    fun toggleInspiration() = mutate { c, _ -> c.copy(state = c.state.copy(inspiration = !c.state.inspiration)) }

    fun setExhaustion(level: Int) = mutate { c, _ -> c.copy(state = c.state.copy(exhaustion = level.coerceIn(0, 6))) }

    fun toggleCondition(name: String) =
        mutate { c, _ ->
            val list = c.state.conditions
            c.copy(state = c.state.copy(conditions = if (name in list) list - name else list + name))
        }

    // --- Actions / resources ---

    fun spend(resourceId: String, amount: Int = 1) =
        mutate { c, s ->
            when (val r = spendResource(c, s, resourceId, amount)) {
                is AppResult.Success -> r.value
                is AppResult.Failure -> fail(r.error)
            }
        }

    // --- Spells ---

    /** Marks a slot of [levelIndex] (0 = 1st level) as spent, or restores one if [spent] is false. */
    fun setSlotSpent(levelIndex: Int, spent: Boolean) =
        mutate { c, s ->
            val total = s.spellSlots.getOrNull(levelIndex) ?: return@mutate c
            val used = c.state.spellSlotsUsed.toMutableList()
            while (used.size <= levelIndex) used += 0
            used[levelIndex] = (used[levelIndex] + if (spent) 1 else -1).coerceIn(0, total)
            c.copy(state = c.state.copy(spellSlotsUsed = used))
        }

    fun setPrepared(spellIds: List<String>) {
        edit {
            val c = mutable.value.character ?: return@edit
            when (val r = prepareSpells(c, spellIds)) {
                is AppResult.Success -> publish(r.value, save = true)
                is AppResult.Failure -> mutable.update { it.copy(message = r.error.toUiText()) }
            }
        }
    }

    // --- Inventory & notes ---

    fun toggleEquipped(position: Int) =
        mutate { c, _ ->
            val inv = c.state.inventory.toMutableList()
            val e = inv.getOrNull(position) ?: return@mutate c
            // The item moves to the other group, where its old place means nothing.
            inv[position] = e.copy(equipped = !e.equipped, sortIndex = null)
            c.copy(state = c.state.copy(inventory = inv))
        }

    /** Keeps the order the player gave one group of items: [positions] are their inventory indices, first to last. */
    fun reorderInventory(positions: List<Int>) =
        mutate { c, _ ->
            val inv =
                c.state.inventory.mapIndexed { i, e ->
                    val place = positions.indexOf(i)
                    if (place < 0) e else e.copy(sortIndex = place)
                }
            c.copy(state = c.state.copy(inventory = inv))
        }

    /** Drops the player's own order: every group is listed by name again. */
    fun sortInventoryByName() =
        mutate { c, _ ->
            c.copy(state = c.state.copy(inventory = c.state.inventory.map { it.copy(sortIndex = null) }))
        }

    fun addItem(id: String?, name: String) =
        mutate { c, _ ->
            c.copy(
                state =
                    c.state.copy(
                        inventory =
                            c.state.inventory + InventoryEntry(id = id, name = name),
                    ),
            )
        }

    /** Adds a custom item whose [effects] (see [CustomEffect.key]) apply while it is equipped; zero effects are dropped. */
    fun addCustomItem(name: String, effects: Map<String, Int>, equipped: Boolean = true) =
        mutate { c, _ ->
            val entry = InventoryEntry(name = name.trim(), equipped = equipped, grants = customItemGrants(effects))
            c.copy(state = c.state.copy(inventory = c.state.inventory + entry))
        }

    fun removeItem(position: Int) =
        mutate {
            c,
            _,
            ->
            c.copy(
                state =
                    c.state.copy(
                        inventory =
                            c.state.inventory.filterIndexed {
                                i,
                                _,
                                ->
                                i != position
                            },
                    ),
            )
        }

    fun setQuantity(position: Int, qty: Int) =
        mutate { c, _ ->
            val inv = c.state.inventory.toMutableList()
            val e = inv.getOrNull(position) ?: return@mutate c
            inv[position] = e.copy(qty = qty.coerceAtLeast(1))
            c.copy(state = c.state.copy(inventory = inv))
        }

    fun adjustCurrency(unit: CoinUnit, delta: Int) =
        mutate { c, _ -> c.copy(state = c.state.copy(currency = c.state.currency.adjusted(unit, delta))) }

    fun setNotes(text: String) = mutate { c, _ -> c.copy(profile = c.profile.copy(notes = text)) }

    fun setBackstory(text: String) = mutate { c, _ -> c.copy(profile = c.profile.copy(backstory = text)) }

    // --- Choices and level up ---

    fun setChoice(key: String, picks: List<String>) = mutate { c, _ -> applyChoice(c, key, picks) }

    fun levelUp(classId: String, hpRoll: Int?) {
        edit {
            val c = mutable.value.character ?: return@edit
            when (val r = levelUp(c, classId, hpRoll)) {
                is AppResult.Success -> publish(r.value, save = true)
                is AppResult.Failure -> mutable.update { it.copy(message = r.error.toUiText()) }
            }
        }
    }

    /** What the player may level in: current classes first, then every other class (multiclass). */
    fun levelUpClasses(): List<ClassDef> {
        val s = mutable.value
        val current =
            s.character
                ?.build
                ?.classes
                ?.map { it.classId }
                .orEmpty()
        val all = s.index.all<ClassDef>().sortedBy { it.name }
        return all.filter { it.id in current } + all.filter { it.id !in current }
    }

    fun rollDie(sides: Int): Int = random.nextInt(1, sides + 1)

    // --- Rests ---

    fun startShortRest() = mutable.update { it.copy(shortRest = ShortRestDraft()) }

    fun cancelShortRest() = mutable.update { it.copy(shortRest = null) }

    /** Rolls one Hit Die inside the open Short Rest. */
    fun rollHitDie(die: Int) {
        val s = mutable.value
        val draft = s.shortRest ?: return
        if ((s.hitDiceLeft()[die] ?: 0) <= 0) return
        mutable.update { it.copy(shortRest = draft.copy(rolls = draft.rolls + HitDieRoll(die, rollDie(die)))) }
    }

    fun finishShortRest() {
        val draft = mutable.value.shortRest ?: return
        mutate { c, s ->
            when (val r = takeShortRest(c, s, draft.rolls)) {
                is AppResult.Success -> r.value
                is AppResult.Failure -> fail(r.error)
            }
        }
        mutable.update { it.copy(shortRest = null) }
    }

    fun takeLongRest() = mutate { c, s -> takeLongRest(c, s) }

    fun clearMessage() = mutable.update { it.copy(message = null) }

    // --- plumbing ---

    private class Rejected(
        val error: com.herosheet.core.AppError,
    ) : Exception(error.message)

    private fun fail(error: com.herosheet.core.AppError): Nothing = throw Rejected(error)

    /**
     * Runs one edit at a time. An edit is finished even if the screen goes away and the view model is cleared meanwhile:
     * otherwise the last tap or the last words of a note, still waiting for their turn, would not be saved (ADR-034).
     */
    private fun edit(block: suspend () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable) { lock.withLock { block() } }
        }
    }

    /** Runs [change] on the current character, saves it and recomputes the sheet. */
    private fun mutate(change: (Character, CharacterSheet) -> Character) =
        edit {
            val s = mutable.value
            val c = s.character ?: return@edit
            val sheet = s.sheet ?: return@edit
            try {
                publish(change(c, sheet), save = true)
            } catch (e: Rejected) {
                mutable.update { it.copy(message = e.error.toUiText()) }
            }
        }

    private suspend fun publish(character: Character, save: Boolean) {
        if (save) {
            // Never write back a character that was deleted while this sheet was not on screen.
            if (characters.get(character.id) == null) return markDeleted()
            characters.save(character)
        }
        val index = content.loadIndex(character.packs)
        try {
            val sheet = withContext(Dispatchers.Default) { CharacterEngine(index).compute(character) }
            mutable.update { it.copy(loading = false, character = character, sheet = sheet, index = index) }
        } catch (e: FormulaException) {
            mutable.update {
                it.copy(
                    loading = false,
                    character = character,
                    index = index,
                    message =
                        e.message?.let { m ->
                            UiText.Raw(m)
                        },
                )
            }
        }
    }
}
