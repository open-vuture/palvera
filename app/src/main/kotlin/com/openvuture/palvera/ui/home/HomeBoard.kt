package com.openvuture.palvera.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.WidgetBounds
import com.openvuture.palvera.ui.BoardRaster
import com.openvuture.palvera.ui.WidgetCells
import com.openvuture.palvera.ui.components.LocalFeedback
import com.openvuture.palvera.ui.theme.GridMetrics
import kotlinx.coroutines.delay

data class HomeBoardActions(
    /** [column], [row] is the cell the item's top left was let go over. */
    val onDrop: (item: HomeItem, column: Int, row: Int) -> Unit,
    val onResize: (WidgetKind, WidgetBounds) -> Unit,
    val minimumCells: (WidgetKind) -> WidgetCells,
    /** A tap on a widget: opens its editor, and the widget stays selected for its handles. */
    val onWidgetOptions: (WidgetKind) -> Unit,
    val initialSelection: WidgetKind? = null,
)

/** Pointer loops keep their first lambdas, so changing state is read here; loops key on id alone. */
@Stable
internal class BoardContext(
    val drag: BoardDrag,
    private val gridState: State<HomeGrid>,
    private val metricsState: State<BoardMetrics>,
    private val editingState: State<Boolean>,
    private val actionsState: State<HomeBoardActions>,
    val selection: MutableState<WidgetKind?>,
) {
    /** Where each widget is drawn right now, so its resize handles can follow it. */
    val widgetPositions = HashMap<WidgetKind, Animatable<IntOffset, AnimationVector2D>>()

    val grid: HomeGrid get() = gridState.value
    val metrics: BoardMetrics get() = metricsState.value
    val editing: Boolean get() = editingState.value
    val actions: HomeBoardActions get() = actionsState.value
}

/** grid must already be on raster (onRaster); the drag preview moves blockers live, like Launcher3. */
@Composable
fun HomeBoard(
    grid: HomeGrid,
    raster: BoardRaster,
    editing: Boolean,
    actions: HomeBoardActions,
    widgetContent: @Composable (HomeItem.Widget, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val feedback = LocalFeedback.current
    val noRoomMessage = stringResource(R.string.home_no_room)
    val drag = remember(feedback, noRoomMessage) { BoardDrag(feedback, noRoomMessage) }
    val selection = remember { mutableStateOf(if (editing) actions.initialSelection else null) }
    val gridState = rememberUpdatedState(grid)
    val editingState = rememberUpdatedState(editing)
    val actionsState = rememberUpdatedState(actions)

    LaunchedEffect(editing) {
        if (editing) return@LaunchedEffect
        selection.value = null
        // Leaving edit mode ends any resize, and with it a preview that would otherwise stay.
        drag.cancel()
    }
    // Keep the preview until the store answers or the board jumps; a lost write must not pin it.
    LaunchedEffect(grid) { drag.settle() }
    LaunchedEffect(drag.isAwaitingWrite) {
        if (!drag.isAwaitingWrite) return@LaunchedEffect
        delay(SETTLE_TIMEOUT_MS)
        drag.settle()
    }

    Box(modifier = modifier) {
        val density = LocalDensity.current
        val gutter = GridMetrics.gutter
        val metrics = remember(density, raster) {
            BoardMetrics(
                columns = raster.columns,
                rows = raster.rows,
                cellPx = raster.cellPx.toFloat(),
                originXPx = raster.originXPx,
                originYPx = raster.originYPx,
                gutterPx = with(density) { gutter.toPx() },
            )
        }
        val metricsState = rememberUpdatedState(metrics)
        val board = remember(drag) {
            BoardContext(drag, gridState, metricsState, editingState, actionsState, selection)
        }

        val shown = drag.preview ?: grid

        board.drag.landing?.let { LandingCells(it, metrics) }
        BoardItems(board, shown, editing, widgetContent)
        GuideLines(board.drag.guides, metrics)
    }
}

@Composable
private fun BoardItems(
    board: BoardContext,
    shown: HomeGrid,
    editing: Boolean,
    widgetContent: @Composable (HomeItem.Widget, Modifier) -> Unit,
) {
    val carriedId = board.drag.carriedId
    // Must stay composed: leaving composition would end the pointer loop carrying it.
    val pickup = board.drag.pickup
    val placements = if (carriedId != null && !shown.contains(carriedId) && pickup != null) {
        shown.items + pickup
    } else {
        shown.items
    }

    for (placed in placements) {
        // Keyed by item: positional matching would hand one icon's state to whatever lands there.
        key(placed.id) {
            when (val item = placed.item) {
                // Home holds widgets only; icons left from an older build moved to the menu.
                is HomeItem.Icon -> Unit
                is HomeItem.Widget -> BoardWidget(board, placed, item, editing, widgetContent)
            }
        }
    }

    // Every widget shows its frame in edit mode, or users miss that widgets can be resized.
    if (!editing || carriedId != null) return
    // Fixed id order: a reordered frame is rebuilt, which cancelled its own resize drag.
    for (target in shown.items.sortedBy { it.id }) {
        val kind = (target.item as? HomeItem.Widget)?.kind ?: continue
        key("frame", target.id) {
            val fallback = board.metrics.positionOf(target)
            ResizeHandles(
                placed = target,
                grid = board.grid,
                metrics = board.metrics,
                drag = board.drag,
                drawnAt = { board.widgetPositions[kind]?.value ?: fallback },
                onResize = board.actions.onResize,
                minimumCells = board.actions.minimumCells,
            )
        }
    }
}


private const val SETTLE_TIMEOUT_MS = 1500L
