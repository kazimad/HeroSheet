package com.herosheet.presentation.sheet

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityScoreGrant
import com.herosheet.domain.model.ModifierGrant
import com.herosheet.presentation.i18n.EnStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CustomItemTest {
    @Test
    fun zeroEffectsProduceNoGrants() {
        assertTrue(customItemGrants(mapOf("ac" to 0, "str" to 0)).isEmpty())
        assertTrue(customItemGrants(emptyMap()).isEmpty())
    }

    @Test
    fun effectsBecomeModifierAndAbilityGrants() {
        val grants = customItemGrants(mapOf("ac" to 1, "speed" to -10, "str" to 2, "dex" to -1))
        assertEquals(
            listOf(
                ModifierGrant("ac", "1"),
                ModifierGrant("speed", "-10"),
                AbilityScoreGrant(
                    bonus =
                        mapOf(
                            Ability.STR to 2,
                            Ability.DEX to -1,
                        ),
                ),
            ),
            grants,
        )
    }

    @Test
    fun allSavesBecomeSixSaveModifiers() {
        val grants = customItemGrants(mapOf("saves" to 1))
        assertEquals(Ability.entries.map { "save:${it.id}" }, grants.map { (it as ModifierGrant).target })
    }

    @Test
    fun valuesAreClamped() {
        val grants = customItemGrants(mapOf("ac" to 999))
        assertEquals(listOf(ModifierGrant("ac", CustomEffect.MAX.toString())), grants)
    }

    @Test
    fun summaryIsReadable() {
        val grants = customItemGrants(mapOf("ac" to 1, "saves" to 1, "str" to 2, "initiative" to -1))
        assertEquals("All saves +1, Armor Class +1, Initiative -1, STR +2", customItemSummary(grants, EnStrings))
        assertEquals("", customItemSummary(emptyList(), EnStrings))
    }

    @Test
    fun skillBonusesUseTheEngineSkillTargets() {
        val grants = customItemGrants(mapOf("skill:stealth" to 2, "skill:sleight-of-hand" to -1))
        assertEquals(listOf(ModifierGrant("skill:sleight-of-hand", "-1"), ModifierGrant("skill:stealth", "2")), grants)
        assertEquals("Sleight of Hand (DEX) -1, Stealth (DEX) +2", customItemSummary(grants, EnStrings))
    }

    @Test
    fun everySkillIsOfferedAndHasAnEngineKey() {
        val skills = CustomEffect.entries.filter { it.group == CustomEffectGroup.SKILL }
        assertEquals(18, skills.size)
        assertTrue(skills.all { it.key.startsWith("skill:") })
    }
}
