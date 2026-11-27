package com.herosheet.presentation.sheet

import com.herosheet.domain.model.SpellDef
import com.herosheet.presentation.i18n.Strings

/** Short labels for a spell card: "Action", "Bonus action", "10 minutes". */
fun SpellDef.castingLabel(strings: Strings): String? {
    val ct = castingTime ?: return null
    return strings.castingTime(ct.amount, ct.unit)
}

/** "120 ft", "Self", "Touch", "Self (15-ft cone)", "Sight". */
fun SpellDef.rangeLabel(strings: Strings): String? {
    val r = range ?: return null
    val area = r.area?.let { strings.area(it.size, it.shape) }
    val base =
        when (r.type) {
            "ranged" -> r.distance?.let { strings.feet(it) } ?: strings.rangeType("ranged")
            else -> strings.rangeType(r.type)
        }
    return if (area != null) "$base ($area)" else base
}

/** What the spell does at a glance: "8d6 fire", "Ranged attack · 1d10 fire", "DEX save", or null for utility spells. */
fun SpellDef.effectLabel(strings: Strings): String? =
    listOfNotNull(
        attack?.let { strings.spellAttack(it) },
        save?.let { strings.spellSave(it) },
        damage.takeIf { it.isNotEmpty() }?.joinToString(
            " + ",
        ) { "${strings.dice(it.dice)} ${strings.damageType(it.type)}" },
    ).joinToString(" · ").ifEmpty { null }

/** "Cantrips", "1st level", "2nd level", "3rd level", "4th level" … */
fun spellLevelHeading(level: Int, strings: Strings): String = strings.spellLevelHeading(level)
