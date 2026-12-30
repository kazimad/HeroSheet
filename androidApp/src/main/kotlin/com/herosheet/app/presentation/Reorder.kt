package com.herosheet.app.presentation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.herosheet.app.R

/** The scrolling area a list is in, so that dragging an item to its edge scrolls it. */
class DragViewport(
    val scroll: ScrollState,
) {
    var bounds: Rect = Rect.Zero
}

val LocalDragViewport = compositionLocalOf<DragViewport?> { null }

/** Distance from the viewport edge where dragging starts to scroll, and the fastest scroll step per frame. */
private val SCROLL_EDGE = 64.dp
private val SCROLL_STEP = 12.dp

/**
 * Dragging items of a list into another order. Items are identified by an id; a drag stays within the group passed to
 * [start]. [onReordered] gets the ids of that group in their new order.
 */
class ReorderState {
    var dragged by mutableStateOf<Int?>(null)
        private set

    /** How far the dragged item is from the place it has in the list. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** The dragged group's order; kept after the drop until the list itself shows it. */
    private var order by mutableStateOf<List<Int>?>(null)
    private val heights = mutableMapOf<Int, Int>()
    var pointerY = 0f
    var onReordered: (List<Int>) -> Unit = {}
    private var before: List<Int> = emptyList()

    /** [group] as it should be shown now. */
    fun ordered(group: List<Int>): List<Int> = order?.takeIf { it.size == group.size && it.containsAll(group) } ?: group

    fun measured(id: Int, height: Int) {
        heights[id] = height
    }

    fun start(id: Int, group: List<Int>, y: Float) {
        dragged = id
        offset = 0f
        before = group
        order = group
        pointerY = y
    }

    fun dragBy(delta: Float) {
        val id = dragged ?: return
        var current = order ?: return
        offset += delta
        while (true) {
            val at = current.indexOf(id)
            val to = if (offset > 0) at + 1 else at - 1
            val step = current.getOrNull(to)?.let { heights[it] } ?: break
            if (kotlin.math.abs(offset) <= step / 2) break
            current = current.moved(at, to)
            offset += if (offset > 0) -step else step
        }
        order = current
        // The ends of the group are walls: the item can only lean on them a little.
        val limit = (heights[id] ?: 0) / 4f
        if (current.first() == id) offset = offset.coerceAtLeast(-limit)
        if (current.last() == id) offset = offset.coerceAtMost(limit)
    }

    fun drop() {
        val result = order
        dragged = null
        offset = 0f
        if (result == null || result == before) order = null else onReordered(result)
    }

    /** Moves an item one place without dragging (accessibility actions). */
    fun move(id: Int, group: List<Int>, by: Int): Boolean {
        val at = group.indexOf(id)
        if (at < 0 || at + by !in group.indices) return false
        onReordered(group.moved(at, at + by))
        return true
    }

    /** The list changed, so it is the truth again. */
    fun listChanged() {
        if (dragged == null) order = null
    }

    private fun List<Int>.moved(from: Int, to: Int) = toMutableList().apply { add(to, removeAt(from)) }
}

@Composable
fun rememberReorderState(
    listed: List<Int>,
    onReordered: (List<Int>) -> Unit,
): ReorderState {
    val state = remember { ReorderState() }
    val latest by rememberUpdatedState(onReordered)
    state.onReordered = { latest(it) }
    LaunchedEffect(listed) { state.listChanged() }

    val viewport = LocalDragViewport.current
    val density = LocalDensity.current
    LaunchedEffect(state.dragged, viewport) {
        if (state.dragged == null || viewport == null) return@LaunchedEffect
        val edge = with(density) { SCROLL_EDGE.toPx() }
        val step = with(density) { SCROLL_STEP.toPx() }
        while (true) {
            withFrameNanos {}
            val above = viewport.bounds.top + edge - state.pointerY
            val below = state.pointerY - (viewport.bounds.bottom - edge)
            val speed =
                when {
                    above > 0 -> -step * (above / edge).coerceAtMost(1f)
                    below > 0 -> step * (below / edge).coerceAtMost(1f)
                    else -> continue
                }
            state.dragBy(viewport.scroll.scrollBy(speed))
        }
    }
    return state
}

/**
 * Apply to the whole item, in place of its outer padding: it follows the finger and is drawn above its neighbours while
 * dragged. The measured height includes the [gap], which is what a swap moves the item by.
 */
fun Modifier.reorderableItem(
    state: ReorderState,
    id: Int,
    gap: Dp,
    shape: Shape,
): Modifier =
    this
        .zIndex(if (state.dragged == id) 1f else 0f)
        .onSizeChanged { state.measured(id, it.height) }
        .padding(vertical = gap)
        .graphicsLayer {
            val active = state.dragged == id
            translationY = if (active) state.offset else 0f
            shadowElevation = if (active) 8.dp.toPx() else 0f
            this.shape = shape
        }

/**
 * Press and hold the item to drag it within [group]. Does nothing for a group of one. Screen readers use
 * [reorderActions] instead.
 */
@Composable
fun Modifier.dragToReorder(
    state: ReorderState,
    id: Int,
    group: List<Int>,
): Modifier {
    val currentGroup by rememberUpdatedState(group)
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val haptic = LocalHapticFeedback.current
    if (group.size < 2) return this
    return this
        .onGloballyPositioned { coordinates[0] = it }
        .pointerInput(id) {
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    state.start(id, currentGroup, coordinates[0]?.localToWindow(it)?.y ?: 0f)
                },
                onDragEnd = state::drop,
                onDragCancel = state::drop,
            ) { change, amount ->
                change.consume()
                coordinates[0]?.let { state.pointerY = it.localToWindow(change.position).y }
                state.dragBy(amount.y)
            }
        }
}

/** "Move up" and "move down" for screen readers, on the part of item [id] that gets the focus. */
@Composable
fun Modifier.reorderActions(
    state: ReorderState,
    id: Int,
    group: List<Int>,
): Modifier {
    val up = stringResource(R.string.move_up)
    val down = stringResource(R.string.move_down)
    val at = group.indexOf(id)
    return semantics(mergeDescendants = true) {
        customActions =
            listOfNotNull(
                if (at > 0) CustomAccessibilityAction(up) { state.move(id, group, -1) } else null,
                if (at in 0 until group.lastIndex) {
                    CustomAccessibilityAction(down) { state.move(id, group, 1) }
                } else {
                    null
                },
            )
    }
}
