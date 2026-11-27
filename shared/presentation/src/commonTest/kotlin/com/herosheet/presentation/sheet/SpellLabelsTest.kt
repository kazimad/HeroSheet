package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.CastingTime
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.SpellArea
import com.herosheet.domain.model.SpellDamage
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellRange
import com.herosheet.presentation.i18n.EnStrings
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
        assertEquals("Action", spell().castingLabel(EnStrings))
        assertEquals("Bonus action", spell(CastingTime(unit = "bonus")).castingLabel(EnStrings))
        assertEquals("Reaction", spell(CastingTime(unit = "reaction")).castingLabel(EnStrings))
        assertEquals("10 minutes", spell(CastingTime(10, "minute")).castingLabel(EnStrings))
        assertEquals("1 hour", spell(CastingTime(1, "hour")).castingLabel(EnStrings))
    }

    @Test
    fun range() {
        assertEquals("150 ft", spell(range = SpellRange("ranged", 150)).rangeLabel(EnStrings))
        assertEquals("Touch", spell(range = SpellRange("touch")).rangeLabel(EnStrings))
        assertEquals(
            "Self (15-ft cone)",
            spell(range = SpellRange("self", area = SpellArea("cone", 15))).rangeLabel(EnStrings),
        )
    }

    @Test
    fun effect() {
        assertEquals("8d6 fire", spell(damage = listOf(SpellDamage("8d6", "ref:damage/fire"))).effectLabel(EnStrings))
        assertEquals(
            "Ranged attack · 1d10 fire",
            spell(attack = "ranged", damage = listOf(SpellDamage("1d10", "ref:damage/fire"))).effectLabel(EnStrings),
        )
        assertEquals("DEX save", spell(save = Ability.DEX).effectLabel(EnStrings))
        assertNull(spell().effectLabel(EnStrings))
        assertEquals("Cantrips", spellLevelHeading(0, EnStrings))
        assertEquals("2nd level", spellLevelHeading(2, EnStrings))
        assertEquals("9th level", spellLevelHeading(9, EnStrings))
    }

    @Test
    fun russian() {
        val ru = com.herosheet.presentation.i18n.RuStrings
        assertEquals("Действие", spell().castingLabel(ru))
        assertEquals("10 минут", spell(CastingTime(10, "minute")).castingLabel(ru))
        assertEquals("2 часа", spell(CastingTime(2, "hour")).castingLabel(ru))
        assertEquals("150 фт.", spell(range = SpellRange("ranged", 150)).rangeLabel(ru))
        assertEquals(
            "На себя (конус 15 фт.)",
            spell(range = SpellRange("self", area = SpellArea("cone", 15))).rangeLabel(ru),
        )
        assertEquals("Спасбросок ЛОВ", spell(save = Ability.DEX).effectLabel(ru))
        assertEquals("8к6 огонь", spell(damage = listOf(SpellDamage("8d6", "ref:damage/fire"))).effectLabel(ru))
        assertEquals("Заговоры", spellLevelHeading(0, ru))
        assertEquals("3-й круг", spellLevelHeading(3, ru))
    }
}
