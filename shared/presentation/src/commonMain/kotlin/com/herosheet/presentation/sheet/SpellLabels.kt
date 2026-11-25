package com.herosheet.presentation.sheet

import com.herosheet.domain.model.SpellDef

/** Short labels for a spell card: "Action", "Bonus action", "10 minutes". */
fun SpellDef.castingLabel(): String? {
    val ct = castingTime ?: return null
    return when (ct.unit) {
        "action" -> if (ct.amount == 1) "Action" else "${ct.amount} actions"
        "bonus" -> "Bonus action"
        "reaction" -> "Reaction"
        else -> "${ct.amount} ${ct.unit}${if (ct.amount == 1) "" else "s"}"
    }
}

/** "120 ft", "Self", "Touch", "Self (15-ft cone)", "Sight". */
fun SpellDef.rangeLabel(): String? {
    val r = range ?: return null
    val area = r.area?.let { "${it.size}-ft ${it.shape}" }
    val base =
        when (r.type) {
            "ranged" -> r.distance?.let { "$it ft" } ?: "Ranged"
            else -> r.type.replaceFirstChar { it.uppercase() }
        }
    return if (area != null) "$base ($area)" else base
}

/** What the spell does at a glance: "8d6 fire", "Ranged attack · 1d10 fire", "DEX save", or null for utility spells. */
fun SpellDef.effectLabel(): String? =
    listOfNotNull(
        attack?.let { "${it.replaceFirstChar { c -> c.uppercase() }} attack" },
        save?.let { "${it.name} save" },
        damage.takeIf { it.isNotEmpty() }?.joinToString(" + ") { "${it.dice} ${it.type.substringAfterLast('/')}" },
    ).joinToString(" · ").ifEmpty { null }

/** "Cantrips", "1st level", "2nd level", "3rd level", "4th level" … */
fun spellLevelHeading(level: Int): String =
    when (level) {
        0 -> "Cantrips"
        1 -> "1st level"
        2 -> "2nd level"
        3 -> "3rd level"
        else -> "${level}th level"
    }
