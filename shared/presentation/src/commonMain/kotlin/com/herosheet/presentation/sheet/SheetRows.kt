package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.ReferenceDef
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellListDef
import com.herosheet.domain.usecase.CasterLimit
import com.herosheet.domain.usecase.PickedSpell
import com.herosheet.domain.usecase.SpellCounts
import com.herosheet.domain.usecase.SpellSelectionRules
import com.herosheet.presentation.i18n.Strings

/*
 * Flat, collection-light projections of the sheet. Android reads the domain model directly; SwiftUI uses these,
 * because Kotlin maps and sealed types are awkward to consume from Swift without SKIE.
 */

data class SheetHeader(
    val name: String,
    val classLine: String,
    val subtitle: String,
    val armorClass: Int,
    val initiative: Int,
    val speed: Int,
    val proficiencyBonus: Int,
    val hpCurrent: Int,
    val hpMax: Int,
    val tempHp: Int,
    val pendingChoices: Int,
    val deathSuccesses: Int,
    val deathFailures: Int,
    val inspiration: Boolean,
    /** 0 (none) to 6. */
    val exhaustion: Int,
)

data class AbilityRow(
    /** "STR". */
    val name: String,
    /** "Strength", for screen readers. */
    val fullName: String,
    val score: Int,
    val modifier: Int,
    val save: Int,
    val saveProficient: Boolean,
)

data class SkillRow(
    val name: String,
    val ability: String,
    val bonus: Int,
    val proficient: Boolean,
    val expertise: Boolean,
)

data class ResourceRow(
    val id: String,
    val name: String,
    val left: Int,
    val max: Int,
    val recharge: String,
)

data class FeatureRow(
    val id: String,
    val name: String,
    val level: Int,
    val source: String,
    val description: String,
)

data class InventoryRow(
    val position: Int,
    val name: String,
    val detail: String,
    val qty: Int,
    val equipped: Boolean,
)

data class SlotRow(
    val level: Int,
    val total: Int,
    val used: Int,
)

data class SpellRow(
    val id: String,
    val name: String,
    val level: Int,
    /** Casting time and range: "Action", "120 ft". */
    val tags: List<String>,
    val concentration: Boolean,
    val ritual: Boolean,
    /** What it does at a glance ("8d6 fire"); null for utility spells. */
    val effect: String?,
    /** School, duration and casting condition: "Evocation · Instantaneous". */
    val details: String,
    val description: String,
    val higherLevels: String?,
    val alwaysPrepared: Boolean,
    val selected: Boolean,
)

data class SpellLevelGroup(
    val level: Int,
    /** "Cantrips", "1st level". */
    val heading: String,
    val spells: List<SpellRow>,
)

fun SheetUiState.header(strings: Strings): SheetHeader? {
    val c = character ?: return null
    val s = sheet ?: return null
    val classLine = classLine(c, index)
    return SheetHeader(
        name = c.name,
        classLine = classLine,
        subtitle = originLine(strings),
        armorClass = s.armorClass,
        initiative = s.initiative,
        speed = s.speeds["walk"] ?: 0,
        proficiencyBonus = s.proficiencyBonus,
        hpCurrent = c.state.hp.current,
        hpMax = s.hpMax,
        tempHp = c.state.hp.temp,
        pendingChoices = s.pendingChoices.size,
        deathSuccesses = c.state.deathSaves.success,
        deathFailures = c.state.deathSaves.failure,
        inspiration = c.state.inspiration,
        exhaustion = c.state.exhaustion,
    )
}

fun SheetUiState.abilityRows(strings: Strings): List<AbilityRow> {
    val s = sheet ?: return emptyList()
    return Ability.entries.map {
        AbilityRow(
            strings.abilityAbbr(it),
            strings.ability(it),
            s.abilityScores.getValue(it),
            s.abilityMods.getValue(it),
            s.saves.getValue(it),
            "ref:save/${it.id}" in s.proficiencies["save"].orEmpty(),
        )
    }
}

fun SheetUiState.skillRows(strings: Strings): List<SkillRow> = skillGroups(strings).flatMap { it.skills }

data class SkillGroup(
    val ability: String,
    val skills: List<SkillRow>,
)

/** Skills grouped by ability in STR..CHA order, alphabetical inside a group; abilities without skills are omitted. */
fun SheetUiState.skillGroups(strings: Strings): List<SkillGroup> {
    val byAbility =
        sheet
            ?.skills
            ?.values
            .orEmpty()
            .groupBy { it.ability }
    return Ability.entries.mapNotNull { ab ->
        val rows =
            byAbility[ab]
                .orEmpty()
                .map {
                    SkillRow(skillName(it.id, strings), strings.abilityAbbr(ab), it.bonus, it.proficient, it.expertise)
                }.sortedBy { it.name }
        rows.takeIf { it.isNotEmpty() }?.let { SkillGroup(strings.abilityAbbr(ab), it) }
    }
}

fun SheetUiState.resourceRows(strings: Strings): List<ResourceRow> {
    val c = character ?: return emptyList()
    return sheet?.resources.orEmpty().map { r ->
        ResourceRow(r.id, r.name, r.max - (c.state.resourcesUsed[r.id] ?: 0), r.max, strings.recharge(r.recharge))
    }
}

fun SheetUiState.featureRows(): List<FeatureRow> =
    sheet?.features.orEmpty().filter { !it.hidden }.sortedWith(compareBy({ it.level ?: 0 }, { it.name })).map {
        FeatureRow(it.id, it.name, it.level ?: 0, nameOf(it.sourceId), it.description)
    }

/**
 * The inventory as listed: equipped items first, then the rest. Within each group the player's own order, if they made
 * one; items without a place in it follow by name. [InventoryRow.position] is the index in the character's inventory.
 */
fun SheetUiState.inventoryRows(strings: Strings): List<InventoryRow> {
    val entries = character?.state?.inventory.orEmpty()
    return entries
        .mapIndexed { i, e ->
            val def = e.id?.let { index[it] as? ItemDef }
            InventoryRow(
                i,
                def?.name ?: e.name ?: strings.item,
                listOfNotNull(
                    def?.category?.let { strings.itemCategory(it) },
                    def?.armor?.let {
                        strings.armorClassShort(it.baseAc)
                    },
                    customItemSummary(e.grants, strings).takeIf { it.isNotEmpty() },
                ).joinToString(" · "),
                e.qty,
                e.equipped,
            )
        }.sortedWith(
            compareByDescending<InventoryRow> { it.equipped }
                .thenBy { entries[it.position].sortIndex ?: Int.MAX_VALUE }
                .thenBy { sortName(it.name) }
                .thenBy { it.position },
        )
}

/** Alphabetical order that ignores case and puts the Russian "ё" with "е" instead of after "я". */
private fun sortName(name: String) = name.lowercase().replace('ё', 'е')

fun SheetUiState.slotRows(): List<SlotRow> {
    val c = character ?: return emptyList()
    return sheet?.spellSlots.orEmpty().mapIndexed {
        i,
        total,
        ->
        SlotRow(i + 1, total, c.state.spellSlotsUsed.getOrElse(i) { 0 })
    }
}

/** Spells the character has (prepared, always prepared, granted). */
fun SheetUiState.knownSpellRows(strings: Strings): List<SpellRow> {
    val c = character ?: return emptyList()
    val s = sheet ?: return emptyList()
    return (c.state.preparedSpells + s.alwaysPrepared + s.grantedSpells)
        .distinct()
        .mapNotNull { index.find<SpellDef>(it) }
        .sortedWith(compareBy({ it.level }, { it.name }))
        .map { it.toRow(always = it.id in s.alwaysPrepared, selected = true, strings = strings) }
}

/** [knownSpellRows] whose name contains [query], by spell level. */
fun SheetUiState.knownSpellGroups(strings: Strings, query: String = ""): List<SpellLevelGroup> =
    knownSpellRows(strings)
        .filter { it.name.contains(query.trim(), ignoreCase = true) }
        .groupBy { it.level }
        .map { (level, spells) -> SpellLevelGroup(level, spellLevelHeading(level, strings), spells) }

/** Spells the player may pick from (class lists, up to the highest available slot level). */
fun SheetUiState.availableSpellRows(strings: Strings): List<SpellRow> {
    val c = character ?: return emptyList()
    val s = sheet ?: return emptyList()
    val maxLevel = maxOf(s.spellSlots.size, s.pactSlots?.slotLevel ?: 0)
    return s.spellcasting
        .mapNotNull { sc -> sc.spellList }
        .flatMap { index.find<SpellListDef>(it)?.spells.orEmpty() }
        .distinct()
        .mapNotNull { index.find<SpellDef>(it) }
        .filter { it.level <= maxLevel && it.id !in s.alwaysPrepared }
        .sortedWith(compareBy({ it.level }, { it.name }))
        .map { it.toRow(always = false, selected = it.id in c.state.preparedSpells, strings = strings) }
}

/** Per-class spell limits of the sheet's casters, as the [SpellSelectionRules] expect them. */
fun SheetUiState.casterLimits(): List<CasterLimit> =
    sheet?.spellcasting.orEmpty().map { sc ->
        CasterLimit(
            classId = sc.classId,
            spellList =
                sc.spellList
                    ?.let { index.find<SpellListDef>(it) }
                    ?.spells
                    ?.toSet()
                    .orEmpty(),
            cantrips = sc.cantripsKnown ?: 0,
            prepared = sc.spellsPrepared,
        )
    }

private fun SheetUiState.picks(selected: Set<String>) =
    selected.mapNotNull { id -> index.find<SpellDef>(id)?.let { PickedSpell(id, it.level) } }

/** Counts for "Cantrips 2/3 · Prepared 4/5" while the player edits [selected] (always-prepared spells are not in it). */
fun SheetUiState.spellCounts(selected: Set<String>): SpellCounts =
    SpellSelectionRules.counts(picks(selected), casterLimits())

/** False when [spellId] is not selected yet and selecting it would exceed a class limit: the UI disables the row. */
fun SheetUiState.canPickSpell(selected: Set<String>, spellId: String): Boolean {
    if (spellId in selected) return true
    val spell = index.find<SpellDef>(spellId) ?: return false
    return SpellSelectionRules.canAdd(picks(selected), PickedSpell(spellId, spell.level), casterLimits())
}

fun SpellCounts.label(strings: Strings): String = strings.spellCounts(cantrips, cantripsMax, prepared, preparedMax)

/** SRD text of a condition by display name ("Blinded"), without Markdown emphasis; null when the pack lacks it. */
fun SheetUiState.conditionDescription(name: String): String? =
    index.find<ReferenceDef>("srd-2024:condition/${name.lowercase()}")?.description?.replace("**", "")

private fun SpellDef.toRow(always: Boolean, selected: Boolean, strings: Strings) =
    SpellRow(
        id = id,
        name = name,
        level = level,
        tags = listOfNotNull(castingLabel(strings), rangeLabel(strings)),
        concentration = concentration,
        ritual = ritual,
        effect = effectLabel(strings),
        details =
            listOfNotNull(
                strings.school(school),
                duration?.let { strings.duration(it.amount, it.unit, it.type) },
                castingTime?.condition,
            ).joinToString(" · "),
        description = description.orEmpty(),
        higherLevels = higherLevels,
        alwaysPrepared = always,
        selected = selected,
    )

private fun skillName(id: String, strings: Strings): String {
    val slug = id.substringAfterLast('/')
    return strings.skill(slug) ?: slug.split('-').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
}

data class HitDieRow(
    val die: Int,
    val left: Int,
)

fun SheetUiState.hitDiceRows(): List<HitDieRow> =
    hitDiceLeft().entries.sortedBy { it.key }.map { (die, left) -> HitDieRow(die, left) }

/** Armor class, ability and skill lines for the whole sheet in one call, to keep Swift code small. */
fun SheetUiState.conditionNames(): List<String> = character?.state?.conditions.orEmpty()

val ALL_CONDITIONS: List<String> =
    listOf(
        "Blinded",
        "Charmed",
        "Deafened",
        "Frightened",
        "Grappled",
        "Incapacitated",
        "Invisible",
        "Paralyzed",
        "Petrified",
        "Poisoned",
        "Prone",
        "Restrained",
        "Stunned",
        "Unconscious",
    )

/** "Human (Small) · Soldier": species with the chosen size, then the background. */
fun SheetUiState.originLine(strings: Strings): String {
    val c = character ?: return ""
    val size = sheet?.size?.let { " (${strings.size(it)})" }.orEmpty()
    return "${nameOf(c.build.speciesId)}$size · ${nameOf(c.build.backgroundId)}"
}
