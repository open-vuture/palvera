package com.openvuture.palvera.launcher.home

/** [moved] collided and went to the nearest free spot; [dropped] found none. */
data class RasterChange(val grid: HomeGrid, val moved: List<String>, val dropped: List<String>)

/** Monotonic edge rounding never overlaps; only the one-cell minimum can, then relocate or drop. */
fun HomeGrid.onRaster(columns: Int, rows: Int): RasterChange {
    if (columns == this.columns && rows == this.rows) return RasterChange(this, emptyList(), emptyList())
    var result = HomeGrid(columns, rows)
    val moved = mutableListOf<String>()
    val dropped = mutableListOf<String>()
    for (placed in items.sortedWith(compareBy({ it.y }, { it.x }, { it.id }))) {
        val scaled = placed.scaledOnto(this.columns, this.rows, columns, rows)
        if (result.isFree(scaled.rect)) {
            result = result.copy(items = result.items + scaled)
            continue
        }
        val spot = result.nearestFreeSpot(scaled)
        if (spot == null) {
            dropped += placed.id
        } else {
            moved += placed.id
            result = result.copy(items = result.items + spot)
        }
    }
    return RasterChange(result, moved, dropped)
}

private fun GridItem.scaledOnto(fromColumns: Int, fromRows: Int, toColumns: Int, toRows: Int): GridItem {
    val left = scaleEdge(x, fromColumns, toColumns)
    val top = scaleEdge(y, fromRows, toRows)
    val right = scaleEdge(x + item.width, fromColumns, toColumns)
    val bottom = scaleEdge(y + item.height, fromRows, toRows)
    val scaled = when (val item = item) {
        // Icons only pass through on their way to the menu; they keep their one cell.
        is HomeItem.Icon -> item
        is HomeItem.Widget -> item.copy(
            width = (right - left).coerceIn(HomeItem.Widget.MIN_SPAN, toColumns),
            height = (bottom - top).coerceIn(HomeItem.Widget.MIN_SPAN, toRows),
        )
    }
    // A widget raised to the minimum at the far edge would stick out; it steps back inside.
    return GridItem(
        scaled,
        left.coerceAtMost(toColumns - scaled.width).coerceAtLeast(0),
        top.coerceAtMost(toRows - scaled.height).coerceAtLeast(0),
    )
}

/** [edge] of a raster [from] cells long on one [to] cells long, rounded half up, in whole numbers. */
private fun scaleEdge(edge: Int, from: Int, to: Int): Int =
    ((2L * edge * to + from) / (2L * from)).toInt()

private fun HomeGrid.nearestFreeSpot(placed: GridItem): GridItem? {
    var best: GridItem? = null
    var bestDistance = Long.MAX_VALUE
    for (row in 0..rows - placed.item.height) for (column in 0..columns - placed.item.width) {
        if (!isFree(CellRect(column, row, placed.item.width, placed.item.height))) continue
        val dx = (column - placed.x).toLong()
        val dy = (row - placed.y).toLong()
        val distance = dx * dx + dy * dy
        if (distance < bestDistance) {
            bestDistance = distance
            best = placed.copy(x = column, y = row)
        }
    }
    return best
}
