package com.openvuture.palvera.ui.drawer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.components.AppIcon
import com.openvuture.palvera.ui.components.rememberAppIcon
import com.openvuture.palvera.ui.theme.DrawerMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** The drawer's grid, full screen: a long press picks an app up, letting go stores the whole order. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArrangeGrid(
    keys: List<String>,
    labelOf: (String) -> String,
    appearanceKey: Any,
    pitch: Dp,
    iconSize: Dp,
    showLabels: Boolean,
    onArranged: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    // Set from a lift until the store hands back the saved order, so a dropped app never springs back.
    var arranging by remember { mutableStateOf<List<String>?>(null) }
    var held by remember { mutableStateOf<HeldApp?>(null) }
    val shown = arranging ?: keys
    val latestKeys by rememberUpdatedState(keys)
    val latestArranged by rememberUpdatedState(onArranged)
    LaunchedEffect(keys) { if (held == null) arranging = null }

    fun letGo() {
        val order = arranging
        held = null
        if (order == null || order == latestKeys) {
            arranging = null
        } else {
            latestArranged(order)
        }
    }

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edgeZonePx = with(density) { EDGE_ZONE.toPx() }
    val edgeStepPx = with(density) { EDGE_STEP.toPx() }
    val startPaddingPx = with(density) { Palvera.space.lg.toPx() }
    // Item offsets leave the content padding out; pointer positions include it.
    fun contentPoint(point: Offset) = point - Offset(startPaddingPx, gridState.layoutInfo.beforeContentPadding.toFloat())

    // Near the top or bottom edge the grid scrolls under the held app, every frame until it leaves the zone.
    LaunchedEffect(held != null) {
        while (held != null) {
            withFrameNanos { }
            val current = held ?: break
            val viewport = gridState.layoutInfo.viewportSize.height.toFloat()
            val speed = edgeSpeed(current.finger.y, viewport, edgeZonePx, edgeStepPx)
            if (speed != 0f) {
                gridState.scrollBy(speed)
                arranging = movedUnder(gridState, arranging ?: break, current.key, contentPoint(current.finger))
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = DrawerMetrics.PANEL_ALPHA),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        // As in the drawer: a stretch at the list's end would pull the grid out from under the held app.
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val grid = rememberDrawerGrid(width = maxWidth - Palvera.space.lg * 2, pitch = pitch, iconSize = iconSize)
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(grid.columns),
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            // Watched before the icons see it: their own click would otherwise swallow the long press.
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                // The timeout running out with the finger still resting is the long press.
                                val letGoEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { awaitLiftOrSlop(down.id, down.position) }
                                if (letGoEarly != null) return@awaitEachGesture
                                val key = itemAt(gridState, contentPoint(down.position)) ?: return@awaitEachGesture
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                arranging = arranging ?: latestKeys
                                held = HeldApp(key, down.position, grab = contentPoint(down.position) - slotOf(gridState, key))
                                while (true) {
                                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                    change.consume()
                                    if (!change.pressed) break
                                    val moved = held?.copy(finger = change.position) ?: break
                                    held = moved
                                    arranging = movedUnder(gridState, arranging ?: break, key, contentPoint(change.position))
                                }
                                letGo()
                            }
                        },
                    contentPadding = PaddingValues(
                        start = Palvera.space.lg,
                        end = Palvera.space.lg,
                        top = DrawerMetrics.gridTopPadding,
                        bottom = Palvera.space.xxl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(grid.rowGap),
                ) {
                    items(shown, key = { it }) { key ->
                        ArrangeCell(
                            key = key,
                            label = labelOf(key),
                            held = held?.takeIf { it.key == key },
                            gridState = gridState,
                            contentPoint = ::contentPoint,
                            iconSize = iconSize,
                            appearanceKey = appearanceKey,
                            showLabel = showLabels,
                            onMove = { by ->
                                val index = shown.indexOf(key)
                                if (index + by in shown.indices) latestArranged(shown.moved(index, index + by))
                            },
                            canMove = { by -> shown.indexOf(key) + by in shown.indices },
                            // The held cell follows the finger itself; a placement animation would fight it.
                            modifier = if (held?.key == key) Modifier else Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ArrangeCell(
    key: String,
    label: String,
    held: HeldApp?,
    gridState: LazyGridState,
    contentPoint: (Offset) -> Offset,
    iconSize: Dp,
    appearanceKey: Any,
    showLabel: Boolean,
    onMove: (by: Int) -> Unit,
    canMove: (by: Int) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val icon = rememberAppIcon(key, iconSize, appearanceKey)
    val earlier = stringResource(R.string.drawer_move_earlier)
    val later = stringResource(R.string.drawer_move_later)
    AppIcon(
        label = label,
        icon = icon,
        iconSize = iconSize,
        onClick = {},
        onLongClick = null,
        labelOnWallpaper = false,
        showLabel = showLabel,
        keepLabelSlot = true,
        modifier = modifier
            .then(if (held != null) Modifier.zIndex(1f) else Modifier)
            // Without a finger the app moves one place at a time; a tap does nothing here, so no click is announced.
            .clearAndSetSemantics {
                contentDescription = label
                customActions = listOfNotNull(
                    CustomAccessibilityAction(earlier) { onMove(-1); true }.takeIf { canMove(-1) },
                    CustomAccessibilityAction(later) { onMove(1); true }.takeIf { canMove(1) },
                )
            }
            .graphicsLayer {
                if (held != null) {
                    // Follows the finger from wherever its slot is now.
                    val target = contentPoint(held.finger) - held.grab
                    val slot = slotOf(gridState, key)
                    translationX = target.x - slot.x
                    translationY = target.y - slot.y
                    scaleX = HELD_SCALE
                    scaleY = HELD_SCALE
                }
            }
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.xs),
    )
}

private data class HeldApp(val key: String, val finger: Offset, val grab: Offset)

private suspend fun AwaitPointerEventScope.awaitLiftOrSlop(pointer: PointerId, start: Offset) {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == pointer } ?: return
        if (!change.pressed || (change.position - start).getDistance() > viewConfiguration.touchSlop) return
    }
}

private fun itemAt(gridState: LazyGridState, point: Offset): String? =
    gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
        point.x >= info.offset.x && point.x < info.offset.x + info.size.width &&
            point.y >= info.offset.y && point.y < info.offset.y + info.size.height
    }?.key as? String

/** The cell under [point], or over a gap or the empty tail the nearest one, so the held app never scrolls away. */
private fun nearestItem(gridState: LazyGridState, point: Offset): String? =
    itemAt(gridState, point) ?: gridState.layoutInfo.visibleItemsInfo.minByOrNull { info ->
        val centre = Offset(info.offset.x + info.size.width / 2f, info.offset.y + info.size.height / 2f)
        (centre - point).getDistanceSquared()
    }?.key as? String

private fun slotOf(gridState: LazyGridState, key: String): Offset =
    gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.offset?.toOffset() ?: Offset.Zero

/** The order with the held app moved into the slot nearest the finger. */
private fun movedUnder(gridState: LazyGridState, order: List<String>, heldKey: String, point: Offset): List<String> {
    val under = nearestItem(gridState, point) ?: return order
    val from = order.indexOf(heldKey)
    val to = order.indexOf(under)
    return if (from < 0 || to < 0 || from == to) order else order.moved(from, to)
}

/** [from] taken out and put back at [to]; everything between shifts by one. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this
    val result = toMutableList()
    result.add(to, result.removeAt(from))
    return result
}

/** Pixels per frame: none outside the edge zones, up to [maxStep] at the very edge. */
internal fun edgeSpeed(fingerY: Float, viewportHeight: Float, zone: Float, maxStep: Float): Float = when {
    viewportHeight <= 2 * zone -> 0f
    fingerY < zone -> -maxStep * ((zone - fingerY) / zone).coerceAtMost(1f)
    fingerY > viewportHeight - zone -> maxStep * ((fingerY - (viewportHeight - zone)) / zone).coerceAtMost(1f)
    else -> 0f
}

private fun IntOffset.toOffset() = Offset(x.toFloat(), y.toFloat())

private const val HELD_SCALE = 1.12f
private val EDGE_ZONE = 96.dp

/** At the very edge about a row every few frames. */
private val EDGE_STEP = 18.dp
