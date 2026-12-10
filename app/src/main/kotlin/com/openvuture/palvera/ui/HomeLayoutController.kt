package com.openvuture.palvera.ui

import android.appwidget.AppWidgetProviderInfo
import android.util.Log
import androidx.annotation.StringRes
import com.openvuture.palvera.R
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.launcher.LauncherWidgetHost
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.HomeLayouts
import com.openvuture.palvera.launcher.home.LayoutBook
import com.openvuture.palvera.launcher.home.LayoutOwner
import com.openvuture.palvera.launcher.home.ScreenForm
import com.openvuture.palvera.launcher.home.WidgetBounds
import com.openvuture.palvera.launcher.home.add
import com.openvuture.palvera.launcher.home.disappearedAppWidgetIds
import com.openvuture.palvera.launcher.home.moveTo
import com.openvuture.palvera.launcher.home.onRaster
import com.openvuture.palvera.launcher.home.remove
import com.openvuture.palvera.launcher.home.replaceWidget
import com.openvuture.palvera.launcher.home.resizeWidgetTo
import com.openvuture.palvera.launcher.home.restore
import com.openvuture.palvera.launcher.home.retainWidgets
import com.openvuture.palvera.launcher.home.trustedLiveIds
import com.openvuture.palvera.ui.theme.GridMetrics
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Every write goes through [persist]: a transform on what the store holds, inside the store's edit. */
class HomeLayoutController(
    private val store: PalveraStore,
    private val scope: CoroutineScope,
    private val widgetHost: LauncherWidgetHost,
    /** Read per call: the display size setting can change it while the view model lives on. */
    private val density: () -> Float,
    /** Takes a string resource id. */
    private val report: (Int) -> Unit,
) {
    private val _screenForm = MutableStateFlow(ScreenForm.NarrowPortrait)
    val screenForm: StateFlow<ScreenForm> = _screenForm.asStateFlow()

    /** Never written: an edit moves the stored grid onto it first so what is stored is what was shown. */
    private val rasters = mutableMapOf<ScreenForm, BoardRaster>()

    private val cellDp: Float
        get() = rasters[_screenForm.value]?.cellDp(density()) ?: BoardRaster.CELL_DP

    /** A picture without its own layout gets a copy of the one showing when it goes up. */
    private var owner: LayoutOwner = LayoutOwner.Default
    private var ownerKnown = false

    fun onOwnerChanged(next: LayoutOwner) {
        val previous = owner
        owner = next
        // The first answer after start is no switch: nothing was showing before it.
        val switched = ownerKnown && previous != next
        ownerKnown = true
        if (!switched) return
        scope.launch { store.updateLayoutBook { it.seed(next, previous) } }
    }

    /** The picture left the library: its layout goes, and widgets only it held go back. */
    fun forgetWallpaper(entryId: String) {
        persistBook { it.forget(entryId) }
    }

    /** Where the menu button stands, measured with the raster; applied to every edit's grid. */
    private var corner: ReservedCorner? = null

    fun onScreenMeasured(form: ScreenForm, raster: BoardRaster, corner: ReservedCorner?) {
        _screenForm.value = form
        this.corner = corner
        rasters[form] = raster
    }

    /** On the drawn raster with the button corner closed; the corner is never stored. */
    private fun HomeGrid.forEdit(form: ScreenForm): HomeGrid {
        val raster = rasters[form] ?: return this
        val change = onRaster(raster.columns, raster.rows)
        if (change.grid !== this) {
            Log.i(TAG, "moved $form from ${columns}x$rows onto ${raster.columns}x${raster.rows}: " +
                "${items.size} items, relocated=${change.moved} dropped=${change.dropped}")
        }
        if (change.dropped.isNotEmpty()) Log.w(TAG, "no room on the new raster for ${change.dropped}")
        val corner = corner?.takeIf { form == _screenForm.value }?.rectIn(raster)
        return change.grid.reserving(corner)
    }

    /** Display only: hides lost app widgets; the store keeps everything. */
    fun visible(stored: LayoutBook, showing: LayoutOwner): HomeLayouts {
        val layouts = stored.layoutsFor(showing)
        val live = liveIdsOrNull() ?: return layouts
        return layouts.updateAll { it.withoutDeadWidgets(live) }
    }

    /** [column], [row] is the dropped top left; [form] may reach the view model a frame late. */
    fun dropItem(form: ScreenForm, item: HomeItem, column: Int, row: Int) {
        editOrReport(form, onRefused = R.string.home_no_room) { it.moveTo(item, column, row) }
    }

    /** At the first free spot, as large as the provider says it needs and the grid allows. */
    fun placeWidget(appWidgetId: Int) {
        val info = widgetHost.infoFor(appWidgetId)
        val (minWidthDp, minHeightDp) = drawnMinimumDp(info, info?.minWidth, info?.minHeight)
        place(WidgetKind.App(appWidgetId), framed = true) { grid ->
            widgetCellsFor(minWidthDp, minHeightDp, cellDp, grid.columns, grid.rows)
        }
    }

    /** One of the launcher's own. There is one of each, so adding it twice changes nothing. */
    fun placeNativeWidget(widget: NativeWidget) {
        // Own widgets come unframed: a framed clock cannot take the wallpaper's colour.
        place(WidgetKind.Native(widget), framed = false) { grid ->
            widgetCellsFor(widget.defaultWidthDp, widget.defaultHeightDp, cellDp, grid.columns, grid.rows)
        }
    }

    private fun place(kind: WidgetKind, framed: Boolean, cellsFor: (HomeGrid) -> WidgetCells) {
        var outcome = R.string.home_widget_added
        var refused = false
        editOrReport(
            onRefused = R.string.home_no_room_for_widget,
            onWritten = { report(outcome) },
            onFinished = { written ->
                // A widget that never reached a grid would hold its host id forever.
                if ((refused || !written) && kind is WidgetKind.App) {
                    scope.launch(Dispatchers.Default) { release(setOf(kind.appWidgetId)) }
                }
            },
        ) { grid ->
            if (grid.widget(kind) != null) outcome = R.string.home_widget_already_placed
            val cells = cellsFor(grid)
            // A native widget brings a look of its own from the start; an app widget draws itself.
            val look = if (kind is WidgetKind.Native) WidgetLook() else null
            grid.add(HomeItem.Widget(kind, cells.width, cells.height, showBackground = framed, showBorder = framed, look = look))
                .also { refused = it == null }
        }
    }

    /** From the screen it is on: other shapes keep theirs. Its host id goes back in [persist]. */
    fun removeWidget(kind: WidgetKind) {
        editOrReport(onWritten = { report(R.string.home_widget_removed_plain) }) { it.remove("widget:${kind.encode()}") }
    }

    /** Holds the app widget host id until [settleRemoval] so Undo restores the very same widget. */
    fun removeWidget(kind: WidgetKind, form: ScreenForm, onRemoved: (RemovedWidget) -> Unit) {
        val target = owner
        var removed: GridItem? = null
        (kind as? WidgetKind.App)?.let { heldIds += it.appWidgetId }
        editOrReport(
            form,
            onWritten = { removed?.let { onRemoved(RemovedWidget(target, form, it)) } },
            onFinished = { written -> if (!written || removed == null) settleHeld(kind) },
        ) { grid ->
            removed = grid.items.firstOrNull { (it.item as? HomeItem.Widget)?.kind == kind }
            grid.remove("widget:${kind.encode()}")
        }
    }

    /** Back to its own cells on its original layout and shape; first fitting spot if taken. */
    fun restoreWidget(removed: RemovedWidget) {
        var refused = false
        persistBook(
            onWritten = { if (refused) report(R.string.home_no_room_to_restore) },
            onFinished = { settleRemoval(removed) },
        ) { book ->
            book.update(removed.owner) { layouts -> layouts.edit(removed.form, { it.forEdit(removed.form).restore(removed.placed)?.copy(reserved = null) }) ?: layouts.also { refused = true } }
        }
    }

    /** The Undo window closed: an app widget's held id goes back to the host if nothing holds it. */
    fun settleRemoval(removed: RemovedWidget) {
        val kind = (removed.placed.item as? HomeItem.Widget)?.kind ?: return
        settleHeld(kind)
    }

    private fun settleHeld(kind: WidgetKind) {
        val id = (kind as? WidgetKind.App)?.appWidgetId ?: return
        if (!heldIds.remove(id)) return
        scope.launch {
            val stillPlaced = store.layoutBook.first().appWidgetIds().contains(id)
            if (!stillPlaced) withContext(Dispatchers.Default) { release(setOf(id)) }
        }
    }

    /** App widget ids removed with an Undo still open; [persistBook] leaves them with the host. */
    private val heldIds = mutableSetOf<Int>()

    /** Only on the shape showing now: a widget's look belongs to its wallpaper and orientation. */
    fun restyle(form: ScreenForm, kind: WidgetKind, transform: (HomeItem.Widget) -> HomeItem.Widget) {
        // Shapes following this grid keep what they show; the change belongs to this shape alone.
        persist { layouts -> layouts.storingFollowersOf(form).edit(form) { it.replaceWidget(kind, transform) } ?: layouts }
    }

    /** New bounds for a widget: a handle on any edge can move its top left as well as its size. */
    fun resizeWidget(form: ScreenForm, kind: WidgetKind, bounds: WidgetBounds) {
        val size = clampWidgetSize(WidgetCells(bounds.width, bounds.height), minimumFor(kind))
        editOrReport(form, onRefused = R.string.home_no_room_to_resize) { grid ->
            grid.resizeWidgetTo(kind, anchoredResize(grid, kind, bounds, size))
        }
    }

    /** The undragged edge stays put when the minimum enlarges it, matching the preview. */
    private fun anchoredResize(grid: HomeGrid, kind: WidgetKind, bounds: WidgetBounds, size: WidgetCells): WidgetBounds {
        val placed = grid.items.firstOrNull { (it.item as? HomeItem.Widget)?.kind == kind }
        val movedLeft = placed != null && bounds.x != placed.x
        val movedTop = placed != null && bounds.y != placed.y
        return WidgetBounds(
            x = if (movedLeft) bounds.x + bounds.width - size.width else bounds.x,
            y = if (movedTop) bounds.y + bounds.height - size.height else bounds.y,
            width = size.width,
            height = size.height,
        )
    }

    fun minimumCells(kind: WidgetKind): WidgetCells = minimumFor(kind)

    fun decorateWidget(kind: WidgetKind, background: Boolean, border: Boolean) {
        restyle(_screenForm.value, kind) { it.copy(showBackground = background, showBorder = border) }
    }

    fun setWidgetOpacity(kind: WidgetKind, opacity: Float) {
        val clamped = opacity.coerceIn(HomeItem.Widget.MIN_OPACITY, 1f)
        restyle(_screenForm.value, kind) { it.copy(backgroundOpacity = clamped) }
    }

    /** Null from [transform] leaves the store unchanged and calls [onRefused]. */
    private fun editOrReport(
        form: ScreenForm = _screenForm.value,
        @StringRes onRefused: Int? = null,
        onWritten: (() -> Unit)? = null,
        onFinished: (written: Boolean) -> Unit = {},
        transform: (HomeGrid) -> HomeGrid?,
    ) {
        var refused = false
        persist(
            onWritten = { if (refused) onRefused?.let(report) else onWritten?.invoke() },
            onFinished = onFinished,
        ) { layouts ->
            layouts.edit(form) { grid ->
                val closed = grid.forEdit(form)
                val result = transform(closed)
                // A refusal the board did not predict is a bug; the grid it saw goes to the log.
                if (result == null) {
                    Log.w(TAG, "edit refused on $form: ${closed.columns}x${closed.rows} reserved=${closed.reserved} " +
                        "items=${closed.items.map { "${it.id}@${it.rect}" }}")
                }
                result?.copy(reserved = null)
            } ?: layouts.also { refused = true }
        }
    }

    private fun minimumFor(kind: WidgetKind): WidgetCells = when (kind) {
        // A native widget declares no minimum: its text fits itself to whatever room it gets.
        is WidgetKind.Native -> widgetMinimumCellsFor(0, 0, cellDp)
        is WidgetKind.App -> {
            // A provider that sets no resize minimum may not be drawn below its default size.
            val info = widgetHost.infoFor(kind.appWidgetId)
            val (minWidthDp, minHeightDp) = drawnMinimumDp(
                info,
                widthPx = info?.minResizeWidth?.takeIf { it > 0 } ?: info?.minWidth,
                heightPx = info?.minResizeHeight?.takeIf { it > 0 } ?: info?.minHeight,
            )
            widgetMinimumCellsFor(minWidthDp, minHeightDp, cellDp)
        }
    }

    // Without the host view's padding and the gutter a 40 dp player got 16 dp and drew nothing (issue #5).
    private fun drawnMinimumDp(info: AppWidgetProviderInfo?, widthPx: Int?, heightPx: Int?): Pair<Int, Int> {
        if (info == null) return 0 to 0
        val (paddingWidthPx, paddingHeightPx) = widgetHost.innerPaddingPx(info)
        val gutterDp = GridMetrics.gutter.value.roundToInt()
        fun withSurroundings(sizePx: Int?, paddingPx: Int): Int =
            sizePx.toDp().let { if (it == 0) 0 else it + paddingPx.toDp() + gutterDp }
        return withSurroundings(widthPx, paddingWidthPx) to withSurroundings(heightPx, paddingHeightPx)
    }

    /** Providers report sizes in pixels; the grid is in dp. */
    private fun Int?.toDp(): Int = if (this == null || this <= 0) 0 else (this / density()).roundToInt()

    /** Edits the stored layouts, not the filtered visible ones, or hidden items would be lost. */
    private fun persist(
        onWritten: (() -> Unit)? = null,
        onFinished: (written: Boolean) -> Unit = {},
        edit: (HomeLayouts) -> HomeLayouts,
    ) {
        // Owner read at edit time: a drop belongs to its layout even if the slideshow moves on.
        val target = owner
        persistBook(onWritten, onFinished) { it.update(target, edit) }
    }

    /** [persist] for a change to the whole book; every layout edit ends up here. */
    private fun persistBook(
        onWritten: (() -> Unit)? = null,
        onFinished: (written: Boolean) -> Unit = {},
        edit: (LayoutBook) -> LayoutBook,
    ) {
        scope.launch {
            // A binder call to the widget service, so off the main thread.
            val live = withContext(Dispatchers.Default) { liveIdsOrNull() }
            var released = emptySet<Int>()
            val written = store.updateLayoutBook { stored ->
                val trusted = trustedLiveIds(live, stored)
                val pruned = if (trusted == null) {
                    stored
                } else {
                    stored.updateAll { layouts -> layouts.updateAll { it.withoutDeadWidgets(trusted) } }
                }
                edit(pruned).also { released = disappearedAppWidgetIds(pruned, it) }
            }
            onFinished(written)
            // A lost write means the transform's verdict never happened, whatever it was.
            if (!written) {
                report(R.string.home_could_not_save)
                return@launch
            }
            val releasing = released - heldIds
            if (releasing.isNotEmpty()) withContext(Dispatchers.Default) { release(releasing) }
            onWritten?.invoke()
        }
    }

    /** Only the platform's host hands ids out, and only it wants them back. */
    private fun release(ids: Set<Int>) = ids.forEach { id ->
        try {
            widgetHost.release(id)
        } catch (e: RuntimeException) {
            Log.w(TAG, "cannot release app widget id $id", e)
        }
    }

    private fun liveIdsOrNull(): Set<Int>? = try {
        widgetHost.liveIds()
    } catch (e: RuntimeException) {
        Log.w(TAG, "cannot ask the widget host which ids it owns", e)
        null
    }

    private fun HomeGrid.withoutDeadWidgets(liveIds: Set<Int>): HomeGrid =
        retainWidgets(liveIds.mapTo(mutableSetOf<WidgetKind>()) { WidgetKind.App(it) } + NativeWidget.entries.map { WidgetKind.Native(it) })

    private companion object {
        const val TAG = "HomeLayoutController"
    }
}

data class RemovedWidget(val owner: LayoutOwner, val form: ScreenForm, val placed: GridItem) {
    @get:StringRes
    val labelRes: Int
        get() = when (val kind = (placed.item as? HomeItem.Widget)?.kind) {
            is WidgetKind.Native -> kind.widget.labelRes
            else -> R.string.widget_generic
        }
}
