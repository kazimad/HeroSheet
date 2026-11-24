package com.herosheet.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

/** Smoke test: build a level 1 Paladin through the wizard and land on the sheet. */
class CreateCharacterSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) {
        rule.waitUntil(timeoutMillis = 30_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun next() = rule.onNodeWithText("Next").performClick()

    @Test
    fun createsAPaladin() {
        waitFor("New character")
        rule.onNodeWithText("New character").performClick()

        waitFor("Choose a class")
        waitFor("Paladin") // options load asynchronously
        rule.onNodeWithText("Paladin").performClick()
        next()
        rule.onNodeWithText("Dwarf").performClick()
        next()
        rule.onNodeWithText("Acolyte").performClick()
        // Background ability score increase: +1 to each of the three offered scores.
        repeat(3) { rule.onAllNodesWithText("+")[it].performClick() }
        next()
        rule.onNodeWithText("Standard Array").performClick()
        next()
        rule.onNodeWithText("Athletics").performClick()
        rule.onNodeWithText("Insight").performClick()
        next()
        next() // equipment: default option A
        rule.onNodeWithText("Name").performTextInput("Test Hero")
        rule.onNodeWithText("Create").performClick()

        waitFor("Hit Points")
        rule.onNodeWithText("Test Hero").assertIsDisplayed()
        rule.onNodeWithText("Paladin 1", substring = true).assertIsDisplayed()

        // Level Up to 2: the Fighting Style feat becomes a decision.
        rule.onNodeWithText("Level Up").performClick()
        rule.onNodeWithText("Paladin").performClick()
        rule.onAllNodesWithText("Level Up")[1].performClick()
        waitFor("Paladin 2")
        waitFor("Needs decision (1)")

        // Short Rest: spend a Hit Die, finish.
        rule.onNodeWithText("Short Rest").performClick()
        rule.onNodeWithText("Roll d10").performClick()
        rule.onNodeWithText("Finish rest").performClick()
        // Long Rest.
        rule.onNodeWithText("Long Rest").performClick()
        rule.onNodeWithText("Take Long Rest").performClick()
        waitFor("Hit Points")
    }
}
