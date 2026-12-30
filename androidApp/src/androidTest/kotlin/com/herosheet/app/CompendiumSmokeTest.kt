package com.herosheet.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.herosheet.app.presentation.MainActivity
import org.junit.Rule
import org.junit.Test

/** Smoke test: search the spell compendium, open a spell, then check Settings and the CC-BY text on About. */
class CompendiumSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun searchesSpellsAndShowsLegalText() {
        rule.openCharacterList()
        rule.tap(hasText("Compendium"))
        rule.waitFor(hasText("Search spells"))
        rule.onNodeWithText("Search spells").performTextInput("fireball")
        rule.waitFor(hasText("2 of 339")) // Fireball and Delayed Blast Fireball
        rule.tap(hasText("Fireball"))
        rule.waitFor(hasText("Casting time", substring = true))
        rule.tap(hasText("Close"))

        rule.tap(hasText("Settings"))
        rule.waitFor(hasText("Content packs"))
        rule.waitFor(hasText("System Reference Document 5.2.1", substring = true))
        rule.scrollAndTap(hasText("About & legal"))
        rule.waitFor(hasText("Creative Commons Attribution 4.0", substring = true))
    }
}
