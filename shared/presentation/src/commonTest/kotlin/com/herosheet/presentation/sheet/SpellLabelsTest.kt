package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.CastingTime
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.SpellArea
import com.herosheet.domain.model.SpellDamage
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpellLabelsTest {
    private fun spell(
        cast: CastingTime? = CastingTime(unit = "action"),
        range: SpellRange? = null,
        attack: String? = null,
        save: Ability? = null,
        damage: List<SpellDamage> = emptyList(),
    ) = SpellDef(
        "t:s",
        "Spell",
        Ruleset.RULES_2024,
        level = 1,
        school = "evocation",
        castingTime = cast,
        range = range,
        attack = attack,
        save = save,
        damage = damage,
    )

    @Test
    fun castingTime() {
        assertEquals("Action", spell().castingLabel())
        assertEquals("Bonus action", spell(CastingTime(unit = "bonus")).castingLabel())
        assertEquals("Reaction", spell(CastingTime(unit = "reaction")).castingLabel())
        assertEquals("10 minutes", spell(CastingTime(10, "minute")).castingLabel())
        assertEquals("1 hour", spell(CastingTime(1, "hour")).castingLabel())
    }

    @Test
    fun range() {
        assertEquals("150 ft", spell(range = SpellRange("ranged", 150)).rangeLabel())
        assertEquals("Touch", spell(range = SpellRange("touch")).rangeLabel())
        assertEquals("Self (15-ft cone)", spell(range = SpellRange("self", area = SpellArea("cone", 15))).rangeLabel())
    }

    @Test
    fun effect() {
        assertEquals("8d6 fire", spell(damage = listOf(SpellDamage("8d6", "ref:damage/fire"))).effectLabel())
        assertEquals(
            "Ranged attack · 1d10 fire",
            spell(attack = "ranged", damage = listOf(SpellDamage("1d10", "ref:damage/fire"))).effectLabel(),
        )
        assertEquals("DEX save", spell(save = Ability.DEX).effectLabel())
        assertNull(spell().effectLabel())
        assertEquals("Cantrips", spellLevelHeading(0))
        assertEquals("2nd level", spellLevelHeading(2))
        assertEquals("9th level", spellLevelHeading(9))
    }
}
