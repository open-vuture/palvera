package com.openvuture.palvera.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.launcher.home.ScreenForm
import com.openvuture.palvera.launcher.home.WidgetBounds
import com.openvuture.palvera.launcher.home.onRaster
import com.openvuture.palvera.ui.home.HomeBoard
import com.openvuture.palvera.ui.home.HomeBoardActions
import com.openvuture.palvera.ui.home.HostedWidget

data class WidgetActions(
    val onResize: (ScreenForm, WidgetKind, WidgetBounds) -> Unit,
    /** The smallest a widget may be, from its provider: the resize frame stops there. */
    val minimumCells: (WidgetKind) -> WidgetCells,
    val onEdit: (WidgetKind) -> Unit,
    /** Reselected on return: the board leaves composition while the clock settings are open. */
    val lastEdited: WidgetKind? = null,
)

/** Screen shape comes from the window, so foldables and split-screen get their own grid. */
@Composable
internal fun Home(
    state: PalveraUiState,
    editing: Boolean,
    actions: PalveraActions,
    edgeInset: Dp,
    /** The menu button's bounds in the window, or null when there is none to keep clear. */
    buttonBounds: Rect?,
) {
    val configuration = LocalConfiguration.current
    val form = ScreenForm.of(configuration.screenWidthDp.toFloat(), configuration.screenHeightDp.toFloat())
    var boardBounds by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current
    val corner = remember(buttonBounds, boardBounds, density) { cornerOnBoard(buttonBounds, boardBounds, density) }

    // Only the menu button's corner is closed to widgets.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Top keeps no inset (a status-bar toggle would shift the raster); per side the larger gap.
            .windowInsetsPadding(boardInsets.union(WindowInsets(edgeInset, edgeInset, edgeInset, edgeInset)))
            .onGloballyPositioned { boardBounds = it.boundsInWindow() },
    ) {
        // Computed in the same frame, so no frame is drawn on a wrong-sized raster.
        val raster = remember(constraints.maxWidth, constraints.maxHeight, density) {
            BoardRaster.fitting(constraints.maxWidth, constraints.maxHeight, density.density)
        }
        // Uses the local form; the view model's trails a rotation or fold by a frame.
        val stored = state.layouts.activeFor(form)
        val onBoard = remember(stored, raster) { stored.onRaster(raster.columns, raster.rows).grid }
        val grid = onBoard.reserving(corner?.rectIn(raster))

        // Keyed on the form too: a window can change shape without the raster changing.
        LaunchedEffect(form, raster, corner) { actions.onGridResized(form, raster, corner) }

        HomeBoard(
            grid = grid,
            raster = raster,
            editing = editing,
            actions = HomeBoardActions(
                onDrop = { item, column, row -> actions.onDrop(form, item, column, row) },
                onResize = { kind, bounds -> actions.widgets.onResize(form, kind, bounds) },
                minimumCells = actions.widgets.minimumCells,
                onWidgetOptions = actions.widgets.onEdit,
                initialSelection = actions.widgets.lastEdited,
            ),
            widgetContent = { widget, modifier -> HostedWidget(widget, editing, modifier) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Both rects are window-measured, so panes, insets and hand need no extra math. */
private fun cornerOnBoard(button: Rect?, board: Rect?, density: Density): ReservedCorner? {
    if (button == null || board == null || board.width <= 0f || board.height <= 0f) return null
    val gap = with(density) { CORNER_GAP.toPx() }
    return ReservedCorner(
        left = button.left - gap - board.left,
        top = button.top - gap - board.top,
        right = button.right + gap - board.left,
        bottom = button.bottom + gap - board.top,
    )
}

/** What the board keeps clear of: the navigation bar, and a cutout only on a side. */
private val boardInsets: WindowInsets
    @Composable get() = WindowInsets.navigationBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))

private val CORNER_GAP = 8.dp
