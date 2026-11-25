package com.herosheet.domain

import com.herosheet.domain.usecase.CasterLimit
import com.herosheet.domain.usecase.PickedSpell
import com.herosheet.domain.usecase.SpellSelectionRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpellSelectionRulesTest {
    private fun cantrip(id: String) = PickedSpell(id, 0)

    private fun spell(id: String) = PickedSpell(id, 1)

    private val wizard =
        CasterLimit("wizard", setOf("a", "b", "c", "x", "s1", "s2", "s3", "s4"), cantrips = 2, prepared = 3)
    private val cleric = CasterLimit("cleric", setOf("d", "e", "x", "t1", "t2"), cantrips = 1, prepared = 2)

    @Test
    fun exactlyTheMaximumIsAllowed() {
        val picked = listOf(cantrip("a"), cantrip("b"), spell("s1"), spell("s2"), spell("s3"))
        assertNull(SpellSelectionRules.violation(picked, listOf(wizard)))
    }

    @Test
    fun oneOverTheMaximumIsRejectedSeparatelyForCantripsAndSpells() {
        assertNotNull(SpellSelectionRules.violation(listOf(cantrip("a"), cantrip("b"), cantrip("c")), listOf(wizard)))
        assertNotNull(
            SpellSelectionRules.violation(listOf(spell("s1"), spell("s2"), spell("s3"), spell("s4")), listOf(wizard)),
        )
        // cantrips do not use up prepared slots and the other way round
        assertNull(
            SpellSelectionRules.violation(
                listOf(cantrip("a"), cantrip("b"), spell("s1"), spell("s2"), spell("s3")),
                listOf(wizard),
            ),
        )
    }

    @Test
    fun noLimitMeansAnyNumberOfLeveledSpells() {
        val known = CasterLimit("sorcerer", setOf("s1", "s2", "s3", "s4"), cantrips = 0, prepared = null)
        assertNull(
            SpellSelectionRules.violation(listOf(spell("s1"), spell("s2"), spell("s3"), spell("s4")), listOf(known)),
        )
        assertNull(SpellSelectionRules.counts(emptyList(), listOf(known)).preparedMax)
    }

    @Test
    fun spellsOnlyOnOneClassListCountAgainstThatClass() {
        val casters = listOf(wizard, cleric)
        // cleric holds 2 prepared; a third cleric-only spell fails even though the wizard still has room
        assertNull(SpellSelectionRules.violation(listOf(spell("d"), spell("e")), casters))
        assertNotNull(SpellSelectionRules.violation(listOf(spell("d"), spell("e"), spell("t1")), casters))
        // cleric cantrip limit is 1 on cleric-only cantrips
        assertNotNull(SpellSelectionRules.violation(listOf(cantrip("d"), cantrip("e")), casters))
    }

    @Test
    fun sharedSpellsCanBeAssignedToTheClassWithRoom() {
        val casters = listOf(wizard, cleric)
        // x is on both lists: with wizard full (3) and cleric holding 2 cleric-only spells, x has nowhere to go
        val full = listOf(spell("s1"), spell("s2"), spell("s3"), spell("d"), spell("e"))
        assertNull(SpellSelectionRules.violation(full, casters))
        assertNotNull(SpellSelectionRules.violation(full + spell("x"), casters))
        // with one cleric slot free, x is assigned there
        assertNull(
            SpellSelectionRules.violation(
                listOf(spell("s1"), spell("s2"), spell("s3"), spell("d"), spell("x")),
                casters,
            ),
        )
    }

    @Test
    fun canAddReflectsTheLimit() {
        val picked = listOf(cantrip("a"), cantrip("b"))
        assertFalse(SpellSelectionRules.canAdd(picked, cantrip("c"), listOf(wizard)))
        assertTrue(SpellSelectionRules.canAdd(picked, spell("s1"), listOf(wizard)))
    }

    @Test
    fun countsSumAcrossClasses() {
        val counts = SpellSelectionRules.counts(listOf(cantrip("a"), spell("s1"), spell("d")), listOf(wizard, cleric))
        assertEquals(1, counts.cantrips)
        assertEquals(3, counts.cantripsMax)
        assertEquals(2, counts.prepared)
        assertEquals(5, counts.preparedMax)
    }
}

class CurrencyTest {
    @Test
    fun adjustingOneCoinKeepsTheOthersAndNeverGoesNegative() {
        val purse =
            com.herosheet.domain.model
                .Currency(cp = 3, sp = 5, gp = 10)
        val spent = purse.adjusted(com.herosheet.domain.model.CoinUnit.SP, -8)
        assertEquals(0, spent.sp)
        assertEquals(3, spent.cp)
        assertEquals(10, spent.gp)
        assertEquals(15, purse.adjusted(com.herosheet.domain.model.CoinUnit.GP, 5).gp)
        assertEquals(1, purse.adjusted(com.herosheet.domain.model.CoinUnit.PP, 1).pp)
    }
}
