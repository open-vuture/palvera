package com.openvuture.palvera.ui

import com.openvuture.palvera.launcher.home.CellRect
import com.openvuture.palvera.launcher.home.HomeItem
import kotlin.math.ceil
import kotlin.math.floor

/** Width and height of a widget, in cells of the home grid. */
data class WidgetCells(val width: Int, val height: Int)

/** Four cells by the platform formula 70 x n - 30 dp. */
private const val FALLBACK_WIDTH_DP = 250
private const val FALLBACK_HEIGHT_DP = 110

/** One fine-raster cell (8 dp) would be too small to touch. */
const val MIN_WIDGET_DP = 40

/** Measured from the button itself; no widget may take the cells it touches. */
data class ReservedCorner(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun rectIn(raster: BoardRaster): CellRect? {
        val cell = raster.cellPx.toFloat()
        val x0 = floor((left - raster.originXPx) / cell).toInt().coerceAtLeast(0)
        val y0 = floor((top - raster.originYPx) / cell).toInt().coerceAtLeast(0)
        val x1 = ceil((right - raster.originXPx) / cell).toInt().coerceAtMost(raster.columns)
        val y1 = ceil((bottom - raster.originYPx) / cell).toInt().coerceAtMost(raster.rows)
        if (x1 <= x0 || y1 <= y0) return null
        return CellRect(x0, y0, x1 - x0, y1 - y0)
    }
}

/** Rounded up: below its minimum a widget sticks to its smallest layout. */
fun widgetCellsFor(widthDp: Int, heightDp: Int, cellDp: Float, columns: Int, rows: Int): WidgetCells =
    WidgetCells(
        width = cellsFor(widthDp.orFallback(FALLBACK_WIDTH_DP), cellDp)
            .coerceIn(HomeItem.Widget.MIN_SPAN, columns.coerceIn(HomeItem.Widget.MIN_SPAN, HomeItem.Widget.MAX_WIDTH)),
        height = cellsFor(heightDp.orFallback(FALLBACK_HEIGHT_DP), cellDp)
            .coerceIn(HomeItem.Widget.MIN_SPAN, rows.coerceIn(HomeItem.Widget.MIN_SPAN, HomeItem.Widget.MAX_HEIGHT)),
    )

/** Never below [MIN_WIDGET_DP]; native widgets pass zero. */
fun widgetMinimumCellsFor(minWidthDp: Int, minHeightDp: Int, cellDp: Float): WidgetCells = WidgetCells(
    width = cellsFor(maxOf(minWidthDp, MIN_WIDGET_DP), cellDp).coerceAtMost(HomeItem.Widget.MAX_WIDTH),
    height = cellsFor(maxOf(minHeightDp, MIN_WIDGET_DP), cellDp).coerceAtMost(HomeItem.Widget.MAX_HEIGHT),
)

/** Whether the grid has room is `resizeWidget`'s job, not this one's. */
fun clampWidgetSize(requested: WidgetCells, minimum: WidgetCells): WidgetCells = WidgetCells(
    width = requested.width.coerceIn(minimum.width.coerceAtLeast(HomeItem.Widget.MIN_SPAN), HomeItem.Widget.MAX_WIDTH),
    height = requested.height.coerceIn(minimum.height.coerceAtLeast(HomeItem.Widget.MIN_SPAN), HomeItem.Widget.MAX_HEIGHT),
)

private fun Int.orFallback(fallback: Int): Int = if (this <= 0) fallback else this

private fun cellsFor(dp: Int, cellDp: Float): Int =
    ceil(dp / cellDp).toInt().coerceAtLeast(HomeItem.Widget.MIN_SPAN)
