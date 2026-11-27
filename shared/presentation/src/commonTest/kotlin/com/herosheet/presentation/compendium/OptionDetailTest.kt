package com.herosheet.presentation.compendium

import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.FeatDef
import com.herosheet.domain.model.Feature
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.SubclassDef
import com.herosheet.presentation.i18n.EnStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What the choice pickers can show about an option. */
class OptionDetailTest {
    private val feat = FeatDef("x:alert", "Alert", Ruleset.RULES_2024, description = "**Quick.** You act\nfirst.")
    private val subclass =
        SubclassDef(
            "x:battle-master",
            "Battle Master",
            Ruleset.RULES_2024,
            classId = "x:fighter",
            variants = listOf(Feature("x:battle-master/trip", "Trip Attack", description = "Knock a target down.")),
        )
    private val index = ContentIndex(listOf(feat, subclass).associateBy { it.id })

    @Test
    fun entityOptionHasAPreviewWithoutMarkup() {
        val detail = assertNotNull(CompendiumDetails.forOption("x:alert", index, EnStrings))
        assertEquals("Quick. You act first.", detail.preview(EnStrings))
    }

    @Test
    fun inlineVariantIsNamedAndDescribed() {
        assertEquals("Trip Attack", index.optionName("x:battle-master/trip"))
        val detail = assertNotNull(CompendiumDetails.forOption("x:battle-master/trip", index, EnStrings))
        assertEquals("Knock a target down.", detail.preview(EnStrings))
    }

    @Test
    fun skillsAndAbilitiesHaveNothingToRead() {
        assertNull(CompendiumDetails.forOption("ref:skill/stealth", index, EnStrings))
        assertNull(CompendiumDetails.forOption("ref:ability/str", index, EnStrings))
    }
}
