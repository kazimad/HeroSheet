package com.herosheet.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

/** Smoke test: search the spell compendium, open a spell, then check Settings and the CC-BY text on About. */
class CompendiumSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) {
        rule.waitUntil(timeoutMillis = 30_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun searchesSpellsAndShowsLegalText() {
        waitFor("New character")
        rule.onNodeWithText("Compendium").performClick()
        waitFor("Search spells")
        rule.onNodeWithText("Search spells").performTextInput("fireball")
        waitFor("2 of 339") // Fireball and Delayed Blast Fireball
        rule.onNodeWithText("Fireball").performClick()
        waitFor("Casting time")
        rule.onNodeWithText("Close").performClick()

        rule.onNodeWithText("Settings").performClick()
        waitFor("Content packs")
        waitFor("System Reference Document 5.2.1")
        rule.onNodeWithText("About & legal").performClick()
        waitFor("Creative Commons Attribution 4.0")
    }
}
