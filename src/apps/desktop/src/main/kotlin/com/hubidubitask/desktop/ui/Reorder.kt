package com.hubidubitask.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import com.hubidubitask.mobile.tree.DropTarget

/**
 * Dragging an item in the Projects view to a new place.
 *
 * Every row says where it is ([slot]); the list's box watches the pointer
 * ([holdToDrag]). The box, not the row, follows the finger, because a row
 * scrolled far enough away is taken out of the list and its gesture with it.
 */
class ReorderState {

    /** Where a row sits: its group (a project's id, null for loose items) and place in it. */
    data class Place(val group: String?, val itemIndex: Int?)

    /** The item held, from the moment it lifts until it is let go. */
    var held by mutableStateOf<String?>(null)
        private set
    /** Whether the held item has moved since it lifted: a drag, not a long press. */
    var moving by mutableStateOf(false)
        private set
    /** The pointer, in the box's coordinates. */
    var pointerY by mutableStateOf(0f)
        private set
    /** How far below the held row's top the pointer took it. */
    var grabY = 0f
        private set
    var target by mutableStateOf<DropTarget.Target?>(null)
        private set

    /** Each row's place, set from the list being shown. */
    var places: Map<String, Place> = emptyMap()

    internal var box: LayoutCoordinates? = null
    private val rows = HashMap<String, LayoutCoordinates>()

    internal fun place(key: String, coordinates: LayoutCoordinates) { rows[key] = coordinates }

    /** [key]'s row in the box's coordinates, while it is on screen. */
    fun bounds(key: String): Rect? {
        val b = box?.takeIf { it.isAttached } ?: return null
        val row = rows[key]?.takeIf { it.isAttached } ?: return null
        return b.localBoundingBoxOf(row, clipBounds = false)
    }

    /** The item (never a heading) whose row is under [point]. */
    fun itemAt(point: Offset): String? =
        places.entries.firstOrNull { (key, place) ->
            place.itemIndex != null && bounds(key)?.contains(point) == true
        }?.key

    private fun slots(): List<DropTarget.Slot> =
        places.mapNotNull { (key, place) ->
            bounds(key)?.let { DropTarget.Slot(place.group, place.itemIndex, it.top, it.bottom) }
        }.sortedBy { it.top }

    internal fun lift(id: String, at: Offset) {
        held = id
        moving = false
        pointerY = at.y
        grabY = at.y - (bounds(id)?.top ?: at.y)
        target = null
    }

    internal fun move(at: Offset) {
        moving = true
        pointerY = at.y
        retarget()
    }

    /** Work the target out again: the rows move under a still finger when the list scrolls. */
    internal fun retarget() {
        if (moving) target = DropTarget.at(slots(), pointerY)
    }

    internal fun end() {
        held = null
        moving = false
        target = null
    }

    companion object {
        /** The key of the row heading [group]: a project's name, or the label over the loose items. */
        fun heading(group: String?) = "\u0000heading:" + (group ?: "")
    }
}

/** Tells [state] where this row is, as [key] (an item's id, or [ReorderState.heading]). */
fun Modifier.slot(state: ReorderState, key: String): Modifier =
    onGloballyPositioned { state.place(key, it) }

/**
 * Holding an item's row lifts it. Moving the held finger drags it, and it is
 * dropped where the finger lifts ([onDrop]). Letting go without moving is a
 * long press as before ([onHold]: the item's menu).
 *
 * Before the hold, nothing here takes the pointer: a tap still opens the row
 * and a swipe still scrolls. Once an item is lifted, every event is taken, so
 * the list stays put and the row's tap does not fire on release.
 */
@Composable
fun Modifier.holdToDrag(
    state: ReorderState,
    onHold: (String) -> Unit,
    onDrop: (String, DropTarget.Target) -> Unit,
): Modifier {
    val hold by rememberUpdatedState(onHold)
    val drop by rememberUpdatedState(onDrop)
    val haptic = LocalHapticFeedback.current
    return onGloballyPositioned { state.box = it }.pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val id = state.itemAt(down.position) ?: return@awaitEachGesture
            val slop = viewConfiguration.touchSlop
            // Lifted when the finger stays down and still for a long press.
            val early = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed || event.changes.size > 1) return@withTimeoutOrNull true
                    if ((change.position - down.position).getDistance() > slop) return@withTimeoutOrNull true
                }
            }
            if (early != null) return@awaitEachGesture

            state.lift(id, down.position)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            var dragged = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        val target = state.target
                        state.end()
                        if (!dragged) hold(id) else if (target != null) drop(id, target)
                        break
                    }
                    if (!dragged && (change.position - down.position).getDistance() > slop) dragged = true
                    if (dragged) state.move(change.position)
                }
            } finally {
                state.end()
            }
        }
    }
}

/**
 * While an item is dragged near the top or bottom of the list, scroll it
 * that way, faster the closer the finger is to the edge. Frames are asked
 * for only while there is scrolling to do, not for as long as an item is held.
 */
@Composable
fun ReorderAutoScroll(state: ReorderState, list: LazyListState) {
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    val fastest = with(LocalDensity.current) { 14.dp.toPx() }
    fun step(): Float {
        if (state.held == null || !state.moving) return 0f
        val height = state.box?.takeIf { it.isAttached }?.size?.height?.toFloat() ?: return 0f
        val y = state.pointerY
        return when {
            y < edge && list.canScrollBackward -> -fastest * ((edge - y) / edge).coerceAtMost(1f)
            y > height - edge && list.canScrollForward ->
                fastest * ((y - (height - edge)) / edge).coerceAtMost(1f)
            else -> 0f
        }
    }
    LaunchedEffect(state, list) {
        snapshotFlow { step() != 0f }.collectLatest { scrolling ->
            if (!scrolling) return@collectLatest
            while (true) {
                val by = step()
                if (by == 0f) break
                list.scrollBy(by)
                // The rows have moved under the finger once this frame is laid out.
                withFrameNanos { }
                state.retarget()
            }
        }
    }
}

/**
 * Over the list: the held item, raised and following the finger, and a line
 * where it would land. [row] draws the item with the given id.
 */
@Composable
fun BoxScope.ReorderOverlay(state: ReorderState, row: @Composable (String) -> Unit) {
    val id = state.held ?: return
    val c = HubidubiTaskTheme.colors
    Box(
        Modifier.offset { IntOffset(0, (state.pointerY - state.grabY).roundToInt()) }
            .padding(horizontal = 12.dp).fillMaxWidth()
            .shadow(8.dp).background(c.raised).border(1.dp, c.line)
    ) { row(id) }
    // Over the raised row, which often covers the gap it would go into.
    if (state.moving) state.target?.let { t ->
        Box(
            Modifier.offset { IntOffset(0, t.lineY.roundToInt() - 1.dp.roundToPx()) }
                .padding(horizontal = 12.dp).fillMaxWidth().height(2.dp).background(c.accent)
        )
    }
}
