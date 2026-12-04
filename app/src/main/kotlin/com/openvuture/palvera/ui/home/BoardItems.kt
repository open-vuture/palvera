package com.openvuture.palvera.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.WidgetBounds
import com.openvuture.palvera.ui.BoardRaster
import com.openvuture.palvera.ui.theme.Elevation
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.Stroke

/** A widget takes every touch in its bounds, so moving it needs a board-owned layer. */
@Composable
internal fun BoardWidget(
    board: BoardContext,
    placed: GridItem,
    widget: HomeItem.Widget,
    editing: Boolean,
    widgetContent: @Composable (HomeItem.Widget, Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val metrics = board.metrics
    val isCarried = board.drag.carriedId == widget.id
    val position = rememberSlotPosition(widget.id, metrics.positionOf(placed), metrics, isCarried, editing, board.drag)
    val current by rememberUpdatedState(placed)
    val shape = MaterialTheme.shapes.medium
    val widgetDescription = stringResource(R.string.widget_generic)
    val editLabel = stringResource(R.string.home_widget_edit)
    val actionLabels = widgetActionLabels()
    DisposableEffect(widget.kind, position) {
        board.widgetPositions[widget.kind] = position
        onDispose { board.widgetPositions.remove(widget.kind, position) }
    }

    Box(
        modifier = Modifier
            .offset { if (isCarried) board.drag.carriedPosition() else position.value }
            .zIndex(if (isCarried) CARRIED_Z else 0f)
            .size(
                width = with(density) { metrics.drawnWidthPx(placed).toDp() },
                height = with(density) { metrics.drawnHeightPx(placed).toDp() },
            )
            .then(if (isCarried) Modifier.shadow(Elevation.dragged, shape) else Modifier)
            .testTag(widget.id),
    ) {
        widgetContent(widget, Modifier.fillMaxSize())
        if (!editing) return@Box
        val marks = rememberEditMarks()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(marks.tint)
                .widgetGestures(
                    key = widget.id,
                    gestures = WidgetGestures(
                        // Selects it too, so it returns from the editor with resize handles up.
                        onTap = {
                            board.selection.value = widget.kind
                            board.actions.onWidgetOptions(widget.kind)
                        },
                        onPickUp = {
                            board.selection.value = null
                            board.drag.pickUp(current, position.value)
                        },
                        onDrag = { delta -> board.drag.dragBy(delta, board.grid, board.metrics) },
                        onDrop = {
                            board.drag.release()?.let { (item, column, row) -> board.actions.onDrop(item, column, row) }
                        },
                        onCancel = { board.drag.cancel() },
                    ),
                )
                // The pointer loop has no semantics, so screen readers get the moves as named actions.
                .semantics(mergeDescendants = true) {
                    contentDescription = widgetDescription
                    onClick(label = editLabel) {
                        board.selection.value = widget.kind
                        board.actions.onWidgetOptions(widget.kind)
                        true
                    }
                    customActions = widgetActions(board, current, widget, actionLabels)
                },
        )
    }
}

private class WidgetActionLabels(
    val up: String,
    val down: String,
    val left: String,
    val right: String,
    val wider: String,
    val narrower: String,
    val taller: String,
    val shorter: String,
)

@Composable
private fun widgetActionLabels() = WidgetActionLabels(
    up = stringResource(R.string.home_widget_move_up),
    down = stringResource(R.string.home_widget_move_down),
    left = stringResource(R.string.home_widget_move_left),
    right = stringResource(R.string.home_widget_move_right),
    wider = stringResource(R.string.home_widget_wider),
    narrower = stringResource(R.string.home_widget_narrower),
    taller = stringResource(R.string.home_widget_taller),
    shorter = stringResource(R.string.home_widget_shorter),
)

private fun widgetActions(
    board: BoardContext,
    placed: GridItem,
    widget: HomeItem.Widget,
    labels: WidgetActionLabels,
): List<CustomAccessibilityAction> {
    fun move(label: String, dx: Int, dy: Int) = CustomAccessibilityAction(label) {
        board.actions.onDrop(widget, placed.x + dx, placed.y + dy)
        true
    }
    fun resize(label: String, dw: Int, dh: Int) = CustomAccessibilityAction(label) {
        board.actions.onResize(widget.kind, WidgetBounds(placed.x, placed.y, widget.width + dw, widget.height + dh))
        true
    }
    // A finger-sized step, not one fine cell: six actions per touch target is no way to move.
    val step = BoardRaster.STEP_CELLS
    return listOf(
        move(labels.up, 0, -step),
        move(labels.down, 0, step),
        move(labels.left, -step, 0),
        move(labels.right, step, 0),
        resize(labels.wider, step, 0),
        resize(labels.narrower, -step, 0),
        resize(labels.taller, 0, step),
        resize(labels.shorter, 0, -step),
    )
}

@Composable
internal fun LandingCells(landing: Landing, metrics: BoardMetrics) {
    val density = LocalDensity.current
    val rect = landing.rect
    val color = if (landing.fits) rememberEditMarks().line else MaterialTheme.colorScheme.error
    val inset = with(density) { Palvera.space.xs.roundToPx() }

    Box(
        modifier = Modifier
            .offset {
                val shift = metrics.halfCellShift(rect, landing.halfRight, landing.halfDown)
                metrics.originOf(rect.x, rect.y).let { IntOffset(it.x + inset + shift.x, it.y + inset + shift.y) }
            }
            .size(
                width = with(density) { (metrics.spanWidthPx(rect.width) - inset * 2).toDp() },
                height = with(density) { (metrics.spanHeightPx(rect.height) - inset * 2).toDp() },
            )
            .clip(MaterialTheme.shapes.medium)
            .background(color.copy(alpha = LANDING_ALPHA))
            .testTag(if (landing.fits) DROP_TARGET_TAG else DROP_REFUSED_TAG),
    )
}

@Composable
internal fun GuideLines(guides: Guides, metrics: BoardMetrics) {
    if (guides == Guides.NONE) return
    val marks = rememberEditMarks()
    Canvas(modifier = Modifier.fillMaxSize().zIndex(GUIDE_Z)) {
        val width = Stroke.focus.toPx()
        val left = metrics.originXPx.toFloat()
        val top = metrics.originYPx.toFloat()
        val right = left + metrics.columns * metrics.cellPx
        val bottom = top + metrics.rows * metrics.cellPx
        fun line(from: Offset, to: Offset) {
            drawLine(marks.halo, from, to, strokeWidth = width * 2)
            drawLine(marks.line, from, to, strokeWidth = width)
        }
        for (guide in guides.vertical) metrics.guideXPx(guide).let { x -> line(Offset(x, top), Offset(x, bottom)) }
        for (guide in guides.horizontal) metrics.guideYPx(guide).let { y -> line(Offset(left, y), Offset(right, y)) }
    }
}

/** Over the widgets and under the carried one's frame, so the line reads across the board. */
private const val GUIDE_Z = 1.5f

/** Above its neighbours, so the carried item is never drawn under the ones it passes. */
private const val CARRIED_Z = 1f
internal const val DROP_TARGET_TAG = "drop-target"
internal const val DROP_REFUSED_TAG = "drop-refused"
private const val LANDING_ALPHA = 0.28f

