package com.herosheet.domain.engine

import com.herosheet.domain.model.CastingProgression
import com.herosheet.domain.model.Ruleset

/**
 * Spell slot tables. Values follow the standard 5e Multiclass Spellcaster / full-caster table.
 * TODO: verify every row against SRD 5.2.1 before release (see docs/decisions.md ADR-007).
 */
object SpellSlots {
    /** Slots by effective caster level (index 0 = level 1), listing slots of spell level 1, 2, 3... */
    private val TABLE: List<List<Int>> =
        listOf(
            listOf(2),
            listOf(3),
            listOf(4, 2),
            listOf(4, 3),
            listOf(4, 3, 2),
            listOf(4, 3, 3),
            listOf(4, 3, 3, 1),
            listOf(4, 3, 3, 2),
            listOf(4, 3, 3, 3, 1),
            listOf(4, 3, 3, 3, 2),
            listOf(4, 3, 3, 3, 2, 1),
            listOf(4, 3, 3, 3, 2, 1),
            listOf(4, 3, 3, 3, 2, 1, 1),
            listOf(4, 3, 3, 3, 2, 1, 1),
            listOf(4, 3, 3, 3, 2, 1, 1, 1),
            listOf(4, 3, 3, 3, 2, 1, 1, 1),
            listOf(4, 3, 3, 3, 2, 1, 1, 1, 1),
            listOf(4, 3, 3, 3, 3, 1, 1, 1, 1),
            listOf(4, 3, 3, 3, 3, 2, 1, 1, 1),
            listOf(4, 3, 3, 3, 3, 2, 2, 1, 1),
        )

    fun forCasterLevel(casterLevel: Int): List<Int> =
        if (casterLevel < 1) emptyList() else TABLE[casterLevel.coerceAtMost(20) - 1]

    /** Contribution of one class to the effective caster level. */
    fun casterLevel(progression: CastingProgression, classLevel: Int, ruleset: Ruleset, multiclass: Boolean): Int =
        when (progression) {
            CastingProgression.FULL -> classLevel
            CastingProgression.HALF ->
                when {
                    multiclass -> if (ruleset == Ruleset.RULES_2024) ceilDiv(classLevel, 2) else classLevel / 2
                    // A single half caster uses its own table; in 2014 it starts at class level 2.
                    ruleset == Ruleset.RULES_2014 && classLevel < 2 -> 0
                    else -> ceilDiv(classLevel, 2)
                }
            CastingProgression.THIRD ->
                when {
                    multiclass -> classLevel / 3
                    classLevel < 3 -> 0
                    else -> ceilDiv(classLevel, 3)
                }
            CastingProgression.PACT, CastingProgression.NONE -> 0
        }

    private fun ceilDiv(a: Int, b: Int) = (a + b - 1) / b
}
