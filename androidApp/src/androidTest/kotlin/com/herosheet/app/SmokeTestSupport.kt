package com.herosheet.app

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

private const val TIMEOUT_MS = 30_000L

/** Text or spoken label: buttons with a symbol or an icon only have the latter. */
fun named(name: String, substring: Boolean = false): SemanticsMatcher =
    hasText(name, substring = substring) or hasContentDescription(name, substring = substring)

/** Content loads asynchronously, so every step waits for what it needs. */
fun ComposeTestRule.waitFor(matcher: SemanticsMatcher) =
    waitUntil(matcher.description, TIMEOUT_MS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

/** Waits until the element can be used: a tap on a disabled one does nothing and the test would fail much later. */
fun ComposeTestRule.tap(matcher: SemanticsMatcher) {
    val target = matcher and hasClickAction() and isEnabled()
    waitFor(target)
    onNode(target).performClick()
}

/** For items of a scrolling column, which may start below the fold. */
fun ComposeTestRule.scrollAndTap(matcher: SemanticsMatcher) {
    val target = matcher and hasClickAction() and isEnabled()
    waitFor(target)
    onNode(target).performScrollTo().performClick()
}

/** The app starts on the last character's sheet when there is one (an earlier run or test left it): go back to the list. */
fun ComposeTestRule.openCharacterList() {
    val list = named("New character")
    val back = hasContentDescription("Back")
    waitFor(list or back)
    if (onAllNodes(list).fetchSemanticsNodes().isEmpty()) tap(back)
    waitFor(list)
}
