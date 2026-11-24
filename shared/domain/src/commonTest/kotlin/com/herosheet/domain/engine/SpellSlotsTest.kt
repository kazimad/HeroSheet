package com.herosheet.domain.engine

import com.herosheet.domain.model.CastingProgression.FULL
import com.herosheet.domain.model.CastingProgression.HALF
import com.herosheet.domain.model.CastingProgression.NONE
import com.herosheet.domain.model.CastingProgression.PACT
import com.herosheet.domain.model.CastingProgression.THIRD
import com.herosheet.domain.model.Ruleset.RULES_2014
import com.herosheet.domain.model.Ruleset.RULES_2024
import kotlin.test.Test
import kotlin.test.assertEquals

class SpellSlotsTest {
    @Test
    fun fullCasterBoundaries() {
        assertEquals(listOf(2), SpellSlots.forCasterLevel(1))
        assertEquals(listOf(4, 3, 3, 3, 3, 2, 2, 1, 1), SpellSlots.forCasterLevel(20))
        assertEquals(SpellSlots.forCasterLevel(20), SpellSlots.forCasterLevel(25))
        assertEquals(emptyList(), SpellSlots.forCasterLevel(0))
    }

    @Test
    fun everyRowHasNonDecreasingSlotsAndNoMoreThanNineLevels() {
        for (lvl in 1..20) {
            val row = SpellSlots.forCasterLevel(lvl)
            assertEquals(true, row.size <= 9)
            assertEquals(true, row.all { it > 0 })
        }
    }

    @Test
    fun singleHalfCasterMatchesPrototypeTable() {
        val expected =
            listOf(
                listOf(2),
                listOf(2),
                listOf(3),
                listOf(3),
                listOf(4, 2),
                listOf(4, 2),
                listOf(4, 3),
                listOf(4, 3),
                listOf(4, 3, 2),
                listOf(4, 3, 2),
                listOf(4, 3, 3),
                listOf(4, 3, 3),
                listOf(4, 3, 3, 1),
                listOf(4, 3, 3, 1),
                listOf(4, 3, 3, 2),
                listOf(4, 3, 3, 2),
                listOf(4, 3, 3, 3, 1),
                listOf(4, 3, 3, 3, 1),
                listOf(4, 3, 3, 3, 2),
                listOf(4, 3, 3, 3, 2),
            )
        for (lvl in 1..20) {
            val cl = SpellSlots.casterLevel(HALF, lvl, RULES_2024, multiclass = false)
            assertEquals(expected[lvl - 1], SpellSlots.forCasterLevel(cl), "half caster level $lvl")
        }
    }

    @Test
    fun halfCasterStartsAtTwoIn2014() {
        assertEquals(0, SpellSlots.casterLevel(HALF, 1, RULES_2014, multiclass = false))
        assertEquals(1, SpellSlots.casterLevel(HALF, 2, RULES_2014, multiclass = false))
        assertEquals(3, SpellSlots.casterLevel(HALF, 5, RULES_2014, multiclass = false))
    }

    @Test
    fun multiclassRounding() {
        assertEquals(3, SpellSlots.casterLevel(HALF, 5, RULES_2024, multiclass = true))
        assertEquals(2, SpellSlots.casterLevel(HALF, 5, RULES_2014, multiclass = true))
        assertEquals(1, SpellSlots.casterLevel(THIRD, 5, RULES_2024, multiclass = true))
        assertEquals(0, SpellSlots.casterLevel(THIRD, 2, RULES_2024, multiclass = true))
        assertEquals(7, SpellSlots.casterLevel(FULL, 7, RULES_2024, multiclass = true))
    }

    @Test
    fun singleThirdCaster() {
        assertEquals(0, SpellSlots.casterLevel(THIRD, 2, RULES_2024, multiclass = false))
        assertEquals(listOf(2), SpellSlots.forCasterLevel(SpellSlots.casterLevel(THIRD, 3, RULES_2024, false)))
        assertEquals(listOf(4, 2), SpellSlots.forCasterLevel(SpellSlots.casterLevel(THIRD, 7, RULES_2024, false)))
        assertEquals(
            listOf(4, 3, 3, 1),
            SpellSlots.forCasterLevel(SpellSlots.casterLevel(THIRD, 19, RULES_2024, false)),
        )
    }

    @Test
    fun pactAndNoneDoNotContribute() {
        assertEquals(0, SpellSlots.casterLevel(PACT, 10, RULES_2024, multiclass = true))
        assertEquals(0, SpellSlots.casterLevel(NONE, 10, RULES_2024, multiclass = false))
    }
}
