package com.herosheet.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.herosheet.app.presentation.MainActivity
import org.junit.Rule
import org.junit.Test

/** Smoke test: build a level 1 Paladin through the wizard and land on the sheet. */
class CreateCharacterSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun next() = rule.tap(hasText("Next"))

    private fun inDialog(text: String) = hasText(text) and hasAnyAncestor(isDialog())

    @Test
    fun createsAPaladin() {
        rule.openCharacterList()
        rule.tap(named("New character"))

        rule.waitFor(hasText("Choose a class"))
        rule.scrollAndTap(hasText("Paladin"))
        next()
        rule.scrollAndTap(hasText("Dwarf"))
        next()
        rule.scrollAndTap(hasText("Acolyte"))
        // Background ability score increase: +1 to each of the three offered scores.
        listOf("Intelligence", "Wisdom", "Charisma").forEach { rule.scrollAndTap(named("Increase $it")) }
        next()
        rule.scrollAndTap(hasText("Standard Array"))
        next()
        rule.scrollAndTap(hasText("Athletics"))
        rule.scrollAndTap(hasText("Persuasion")) // not Insight: Acolyte already gives it, so its row is disabled
        next()
        next() // equipment: default option A
        rule.waitFor(hasText("Name") and hasSetTextAction())
        rule.onNode(hasText("Name") and hasSetTextAction()).performTextInput("Test Hero")
        rule.tap(hasText("Create"))

        rule.waitFor(named("Hit points", substring = true))
        rule.onNodeWithText("Test Hero").assertIsDisplayed()
        rule.waitFor(hasText("Paladin 1", substring = true))

        // Level Up to 2 (the current class is preselected): the Fighting Style feat becomes a decision.
        rule.scrollAndTap(hasText("Level Up"))
        rule.tap(inDialog("Level Up"))
        rule.waitFor(hasText("Paladin 2", substring = true))
        rule.waitFor(hasText("Needs decision (1)"))

        // Short Rest: spend a Hit Die, finish.
        rule.scrollAndTap(hasText("Short Rest"))
        rule.tap(inDialog("Roll d10"))
        rule.tap(inDialog("Finish rest"))
        // Long Rest.
        rule.scrollAndTap(hasText("Long Rest"))
        rule.tap(inDialog("Take Long Rest"))
        rule.waitFor(named("Hit points", substring = true))
    }
}
