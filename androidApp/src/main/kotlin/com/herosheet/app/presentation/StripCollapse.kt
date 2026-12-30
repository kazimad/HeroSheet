package com.herosheet.app.presentation

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

private const val STRIP_COLLAPSE_PX = 240

/**
 * Collapses the combat strip while the column under it ([scroll]) is scrolled down, and opens it again at the top.
 *
 * Collapsing makes the column taller, so short content can stop being scrollable and jump to the top by itself; that
 * must not reopen the strip (it would flicker). It reopens when the user scrolls back to the top, pulls down while
 * there, or taps the collapsed strip. Add [connection] to the column with `nestedScroll`, before `verticalScroll`.
 */
class StripCollapse(
    private val scroll: ScrollState,
    initiallyCollapsed: Boolean,
) {
    var collapsed by mutableStateOf(initiallyCollapsed)
        private set

    /** True while [open] scrolls to the top, so the positions passed on the way do not collapse the strip again. */
    private var opening = false

    val connection =
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0 && source == NestedScrollSource.UserInput && scroll.value == 0) collapsed = false
                return Offset.Zero
            }
        }

    suspend fun follow() {
        snapshotFlow { scroll.value to scroll.maxValue }.collect { (value, max) ->
            if (opening) return@collect
            if (value > STRIP_COLLAPSE_PX) collapsed = true else if (value == 0 && max > 0) collapsed = false
        }
    }

    /** Scrolls to the top and shows the full strip. */
    suspend fun open() {
        opening = true
        try {
            scroll.animateScrollTo(0)
            collapsed = false
        } finally {
            opening = false
        }
    }
}

@Composable
fun rememberStripCollapse(scroll: ScrollState): StripCollapse {
    var saved by rememberSaveable { mutableStateOf(false) }
    val collapse = remember(scroll) { StripCollapse(scroll, saved) }
    LaunchedEffect(collapse) { collapse.follow() }
    LaunchedEffect(collapse) { snapshotFlow { collapse.collapsed }.collect { saved = it } }
    return collapse
}
