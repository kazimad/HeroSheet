package com.herosheet.app.presentation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/** Window width from which the app uses its horizontal layout (Material "medium" and up: unfolded foldables, tablets). */
val WIDE_LAYOUT_MIN: Dp = 600.dp

/** A fold that separates the screen into a left and a right half (book posture), in window coordinates. */
@Immutable
data class VerticalHinge(
    val left: Dp,
    val right: Dp,
)

@Immutable
data class WindowLayout(
    val width: Dp,
    val hinge: VerticalHinge?,
) {
    /** Folded phone or narrow window: the original vertical layout. */
    val isWide: Boolean get() = width >= WIDE_LAYOUT_MIN
}

/** Provided once at the root, so panes deep in the tree can align with the hinge. */
val LocalWindowLayout = compositionLocalOf { WindowLayout(width = 0.dp, hinge = null) }

/**
 * The current window size and, on foldables, the hinge. The layout is decided from the window width, not the device
 * model, so tablets, split screen and resizable windows get the same behaviour as an unfolded foldable.
 */
@Composable
fun rememberWindowLayout(): WindowLayout {
    val width = LocalConfiguration.current.screenWidthDp.dp
    val activity = LocalContext.current.findActivity()
    val density = LocalDensity.current
    var hinge by remember { mutableStateOf<VerticalHinge?>(null) }
    if (activity != null) {
        LaunchedEffect(activity) {
            WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
                val fold =
                    info.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull { it.isSeparating && it.orientation == FoldingFeature.Orientation.VERTICAL }
                hinge =
                    fold?.let {
                        with(density) { VerticalHinge(it.bounds.left.toDp(), it.bounds.right.toDp()) }
                    }
            }
        }
    }
    return WindowLayout(width, hinge)
}

private fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/**
 * Two panes side by side. When a vertical hinge crosses this container, the panes are split exactly at the hinge so
 * that nothing is drawn across the fold; otherwise [firstFraction] of the width goes to the first pane.
 */
@Composable
fun TwoPane(
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    firstFraction: Float = 0.4f,
) {
    val hinge = LocalWindowLayout.current.hinge
    var originX by remember { mutableStateOf<Dp?>(null) }
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { originX = with(density) { it.boundsInWindow().left.toDp() } },
    ) {
        val total = maxWidth
        val start = originX
        val split = if (hinge != null && start != null) hingeSplit(hinge, start, total) else null
        Row(Modifier.fillMaxSize()) {
            if (split != null) {
                Box(Modifier.width(split.first).fillMaxHeight()) { first() }
                Spacer(Modifier.width(split.second).fillMaxHeight())
                Box(Modifier.weight(1f).fillMaxHeight()) { second() }
            } else {
                Box(Modifier.width(total * firstFraction).fillMaxHeight()) { first() }
                VerticalDivider()
                Box(Modifier.weight(1f).fillMaxHeight()) { second() }
            }
        }
    }
}

/** First pane width and gap so the gap covers the hinge; null when the hinge is outside this container. */
private fun hingeSplit(
    hinge: VerticalHinge,
    containerLeft: Dp,
    containerWidth: Dp,
): Pair<Dp, Dp>? {
    val firstWidth = hinge.left - containerLeft
    val gap = hinge.right - hinge.left
    return if (firstWidth > 120.dp && firstWidth + gap < containerWidth - 120.dp) firstWidth to gap else null
}
