package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellListDef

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
)

data class AbilityRow(
    val name: String,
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
    val summary: String,
    val description: String,
    val alwaysPrepared: Boolean,
    val selected: Boolean,
)

fun SheetUiState.header(): SheetHeader? {
    val c = character ?: return null
    val s = sheet ?: return null
    val classLine =
        c.build.classes.joinToString(
            " / ",
        ) { "${index.find<ClassDef>(it.classId)?.name ?: nameOf(it.classId)} ${it.level}" }
    return SheetHeader(
        name = c.name,
        classLine = classLine,
        subtitle = originLine(),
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
    )
}

fun SheetUiState.abilityRows(): List<AbilityRow> {
    val s = sheet ?: return emptyList()
    return Ability.entries.map {
        AbilityRow(
            it.name,
            s.abilityScores.getValue(it),
            s.abilityMods.getValue(it),
            s.saves.getValue(it),
            "ref:save/${it.id}" in s.proficiencies["save"].orEmpty(),
        )
    }
}

fun SheetUiState.skillRows(): List<SkillRow> =
    sheet?.skills?.values.orEmpty().sortedBy { it.id }.map {
        SkillRow(prettyName(it.id), it.ability.name, it.bonus, it.proficient, it.expertise)
    }

fun SheetUiState.resourceRows(): List<ResourceRow> {
    val c = character ?: return emptyList()
    return sheet?.resources.orEmpty().map { r ->
        ResourceRow(r.id, r.name, r.max - (c.state.resourcesUsed[r.id] ?: 0), r.max, r.recharge.name)
    }
}

fun SheetUiState.featureRows(): List<FeatureRow> =
    sheet?.features.orEmpty().filter { !it.hidden }.sortedWith(compareBy({ it.level ?: 0 }, { it.name })).map {
        FeatureRow(it.id, it.name, it.level ?: 0, nameOf(it.sourceId), it.description)
    }

fun SheetUiState.inventoryRows(): List<InventoryRow> =
    character?.state?.inventory.orEmpty().mapIndexed { i, e ->
        val def = e.id?.let { index[it] as? ItemDef }
        InventoryRow(
            i,
            def?.name ?: e.name ?: "Item",
            listOfNotNull(
                def?.category,
                def?.armor?.let {
                    "AC ${it.baseAc}"
                },
            ).joinToString(" · "),
            e.qty,
            e.equipped,
        )
    }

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
fun SheetUiState.knownSpellRows(): List<SpellRow> {
    val c = character ?: return emptyList()
    val s = sheet ?: return emptyList()
    return (c.state.preparedSpells + s.alwaysPrepared + s.grantedSpells)
        .distinct()
        .mapNotNull { index.find<SpellDef>(it) }
        .sortedWith(compareBy({ it.level }, { it.name }))
        .map { it.toRow(always = it.id in s.alwaysPrepared, selected = true) }
}

/** Spells the player may pick from (class lists, up to the highest available slot level). */
fun SheetUiState.availableSpellRows(): List<SpellRow> {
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
        .map { it.toRow(always = false, selected = it.id in c.state.preparedSpells) }
}

private fun SpellDef.toRow(always: Boolean, selected: Boolean) =
    SpellRow(
        id = id,
        name = name,
        level = level,
        summary =
            listOfNotNull(
                school.replaceFirstChar { it.uppercase() },
                castingTime?.let { "${it.amount} ${it.unit}" },
                range?.let { r -> r.distance?.let { "$it ft" } ?: r.type },
            ).joinToString(" · "),
        description = description.orEmpty(),
        alwaysPrepared = always,
        selected = selected,
    )

private fun prettyName(id: String) =
    id.substringAfterLast('/').split('-').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }

data class HitDieRow(
    val die: Int,
    val left: Int,
)

fun SheetUiState.hitDiceRows(): List<HitDieRow> =
    hitDiceLeft().toSortedMap().map { (die, left) -> HitDieRow(die, left) }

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
fun SheetUiState.originLine(): String {
    val c = character ?: return ""
    val size = sheet?.size?.let { " (${it.replaceFirstChar(Char::uppercase)})" }.orEmpty()
    return "${nameOf(c.build.speciesId)}$size · ${nameOf(c.build.backgroundId)}"
}
