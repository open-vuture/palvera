package com.openvuture.palvera.ui.home

import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.WidgetBounds
import com.openvuture.palvera.launcher.home.resizeWidgetTo
import com.openvuture.palvera.ui.BoardRaster
import com.openvuture.palvera.ui.WidgetCells
import com.openvuture.palvera.ui.components.LocalFeedback
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Stroke
import kotlin.math.roundToInt

internal enum class ResizeHandle(
    val left: Boolean,
    val top: Boolean,
    val right: Boolean,
    val bottom: Boolean,
    @StringRes val descriptionRes: Int,
) {
    Left(true, false, false, false, R.string.home_resize_left),
    Top(false, true, false, false, R.string.home_resize_top),
    Right(false, false, true, false, R.string.home_resize_right),
    Bottom(false, false, false, true, R.string.home_resize_bottom),
    TopLeft(true, true, false, false, R.string.home_resize_top_left),
    TopRight(false, true, true, false, R.string.home_resize_top_right),
    BottomLeft(true, false, false, true, R.string.home_resize_bottom_left),
    BottomRight(false, false, true, true, R.string.home_resize_bottom_right),
}

/** Launcher3-style resize frame: edges move by fine cells, push others aside, stop where nothing fits. */
@Composable
internal fun ResizeHandles(
    placed: GridItem,
    grid: HomeGrid,
    metrics: BoardMetrics,
    drag: BoardDrag,
    /** Where the widget is drawn right now, read in the layout phase; it may still be moving. */
    drawnAt: () -> IntOffset,
    onResize: (WidgetKind, WidgetBounds) -> Unit,
    minimumCells: (WidgetKind) -> WidgetCells,
) {
    // The stored widget, not the preview's: a resize is measured from what the store holds.
    val kind = (placed.item as? HomeItem.Widget)?.kind ?: return
    val widget = grid.widget(kind) ?: return
    val width = metrics.drawnWidthPx(placed).roundToInt()
    val height = metrics.drawnHeightPx(placed).roundToInt()
    val density = LocalDensity.current
    val marks = rememberEditMarks()

    // Frame follows the drawn widget, on a halo one stroke wider so it reads on any picture.
    Box(
        modifier = Modifier
            .offset { drawnAt() }
            .zIndex(HANDLE_Z)
            .size(with(density) { width.toDp() }, with(density) { height.toDp() })
            .border(Stroke.focus * 2, marks.halo, MaterialTheme.shapes.small)
            .border(Stroke.focus, marks.line, MaterialTheme.shapes.small),
    )

    // Small widgets keep only the handles that fit; too small for any keeps the bottom-right corner.
    val target = with(density) { GridMetrics.minimumTouchTarget.roundToPx() }
    // The frame is a line on a halo twice its width, both drawn inward; the middle of the halo.
    val frameInset = with(density) { Stroke.focus.roundToPx() }
    val handles = when {
        width < target * 3 / 2 && height < target * 3 / 2 -> listOf(ResizeHandle.BottomRight)
        else -> ResizeHandle.entries.filter { handle ->
            when (handle) {
                ResizeHandle.Left, ResizeHandle.Right -> height >= target * 2
                ResizeHandle.Top, ResizeHandle.Bottom -> width >= target * 2
                else -> true
            }
        }
    }
    for (handle in handles) {
        // Edge handles need gesture exclusion or back takes the touch; ~200dp budget per edge.
        val onEdge = (handle.left && placed.x == 0) ||
            (handle.right && placed.x + placed.item.width >= grid.columns)
        // On the middle of the drawn frame, which lies inside the widget's edge, not on the edge.
        val centre = {
            drawnAt().let { origin ->
                IntOffset(
                    origin.x + if (handle.left) frameInset else if (handle.right) width - frameInset else width / 2,
                    origin.y + if (handle.top) frameInset else if (handle.bottom) height - frameInset else height / 2,
                )
            }
        }
        // Keyed by handle: matched by position, the held handle was rebuilt mid-drag and sprang back.
        key(handle) { Handle(handle, centre, onEdge, placed, widget, grid, metrics, drag, onResize, minimumCells) }
    }
}

@Composable
private fun Handle(
    handle: ResizeHandle,
    centre: () -> IntOffset,
    excludeBackGesture: Boolean,
    placed: GridItem,
    widget: HomeItem.Widget,
    grid: HomeGrid,
    metrics: BoardMetrics,
    drag: BoardDrag,
    onResize: (WidgetKind, WidgetBounds) -> Unit,
    minimumCells: (WidgetKind) -> WidgetCells,
) {
    val feedback = LocalFeedback.current
    val description = stringResource(handle.descriptionRes)
    val halfTarget = with(LocalDensity.current) { (GridMetrics.minimumTouchTarget / 2).roundToPx() }

    // The loop below outlives recompositions; it reads the board through these.
    val currentPlaced by rememberUpdatedState(placed)
    val currentWidget by rememberUpdatedState(widget)
    val currentGrid by rememberUpdatedState(grid)
    val currentMetrics by rememberUpdatedState(metrics)
    val currentOnResize by rememberUpdatedState(onResize)
    val currentMinimum by rememberUpdatedState(minimumCells)

    Box(
        modifier = Modifier
            .offset { centre().let { IntOffset(it.x - halfTarget, it.y - halfTarget) } }
            .zIndex(HANDLE_Z)
            .size(GridMetrics.minimumTouchTarget)
            // Full-width side handles sit in the back-gesture band; an inward drag meant back.
            .then(if (excludeBackGesture) Modifier.systemGestureExclusion() else Modifier)
            .semantics { contentDescription = description }
            .pointerInput(widget.kind, handle) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val origin = currentPlaced
                    val start = WidgetBounds(origin.x, origin.y, origin.item.width, origin.item.height)
                    var bounds = start
                    var travelX = 0f
                    var travelY = 0f
                    var committed = false
                    drag.beginAdjusting()
                    feedback.tick()

                    // Whatever ends this loop, an unwritten preview must not stay on screen.
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                            // A cancel arrives as an already-consumed lift and must not be written.
                            if (!change.pressed && change.isConsumed) return@awaitEachGesture
                            val delta = change.positionChange()
                            change.consume()
                            if (!change.pressed) break

                            travelX += delta.x
                            travelY += delta.y
                            val metrics = currentMetrics
                            val minimum = currentMinimum(currentWidget.kind)
                            val next = resizedBounds(
                                start = start,
                                handle = handle,
                                columnsMoved = (travelX / metrics.cellPx).roundToInt(),
                                rowsMoved = (travelY / metrics.cellPx).roundToInt(),
                                limits = ResizeLimits(
                                    minWidth = minimum.width,
                                    minHeight = minimum.height,
                                    // One cell short with a half cell: at the edge the half would drop and the widget jump.
                                    columns = metrics.columns - if (currentWidget.halfCellRight) 1 else 0,
                                    rows = metrics.rows - if (currentWidget.halfCellDown) 1 else 0,
                                ),
                            )
                            if (next == bounds) continue
                            // Blocked by what cannot move out of the way: the edge stays put.
                            val preview = currentGrid.resizeWidgetTo(currentWidget.kind, next)
                            if (preview == null) {
                                // Log the grid on refusal, so a device layout can be read back.
                                val grid = currentGrid
                                Log.w(TAG, "resize refused: ${grid.columns}x${grid.rows} reserved=${grid.reserved} " +
                                    "from=$start to=$next items=${grid.items.map { "${it.id}@${it.rect}" }}")
                                continue
                            }
                            // Felt per step of several cells, like a move; the cells between are silent.
                            val crossedCell = next.feltSteps() != bounds.feltSteps()
                            bounds = next
                            drag.showPreview(preview)
                            drag.showGuides(
                                guidesFor(
                                    AxisPlace(next.x, currentWidget.halfCellRight),
                                    AxisPlace(next.y, currentWidget.halfCellDown),
                                    next.width, next.height,
                                    preview.items.filterNot { it.id == origin.id },
                                    metrics.columns, metrics.rows,
                                ),
                            )
                            if (crossedCell) feedback.threshold()
                        }

                        feedback.gestureEnd()
                        if (bounds == start) return@awaitEachGesture
                        currentOnResize(currentWidget.kind, bounds)
                        drag.awaitWrite()
                        committed = true
                    } finally {
                        drag.showGuides(Guides.NONE)
                        if (!committed) drag.showPreview(null)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val marks = rememberEditMarks()
        // Round and small: a dot on the line, its halo one stroke round it.
        Box(
            modifier = Modifier
                .size(HANDLE_DOT)
                .clip(CircleShape)
                .background(marks.halo)
                .padding(Stroke.focus)
                .clip(CircleShape)
                .background(marks.line),
        )
    }
}

internal data class ResizeLimits(
    val minWidth: Int,
    val minHeight: Int,
    val columns: Int,
    val rows: Int,
    val maxWidth: Int = HomeItem.Widget.MAX_WIDTH,
    val maxHeight: Int = HomeItem.Widget.MAX_HEIGHT,
)

/** Held edges move by cells, clamped to minimum, stored maximum and raster border. */
internal fun resizedBounds(
    start: WidgetBounds,
    handle: ResizeHandle,
    columnsMoved: Int,
    rowsMoved: Int,
    limits: ResizeLimits,
): WidgetBounds {
    var left = start.x
    var right = start.x + start.width
    var top = start.y
    var bottom = start.y + start.height

    if (handle.right) {
        right = (right + columnsMoved).coerceIn(left + minOf(limits.minWidth, limits.columns - left), minOf(limits.columns, left + limits.maxWidth))
    }
    if (handle.left) {
        left = (left + columnsMoved).coerceIn(maxOf(0, right - limits.maxWidth), maxOf(0, right - limits.minWidth))
    }
    if (handle.bottom) {
        bottom = (bottom + rowsMoved).coerceIn(top + minOf(limits.minHeight, limits.rows - top), minOf(limits.rows, top + limits.maxHeight))
    }
    if (handle.top) {
        top = (top + rowsMoved).coerceIn(maxOf(0, bottom - limits.maxHeight), maxOf(0, bottom - limits.minHeight))
    }
    return WidgetBounds(left, top, right - left, bottom - top)
}

private const val TAG = "WidgetResize"

/** Above every widget, so a handle on an edge is never under a neighbour. */
private const val HANDLE_Z = 2f

/** The visible handle, halo included; the touch target round it stays 48dp. */
private val HANDLE_DOT = 12.dp

/** The haptic steps this rectangle's edges fall in, to tell a fine cell from a felt step. */
private fun WidgetBounds.feltSteps(): List<Int> =
    listOf(x, y, x + width, y + height).map { it / BoardRaster.STEP_CELLS }
