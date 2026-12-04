package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.WidgetKind
import kotlin.math.abs
import kotlin.math.sign

// Ported from AOSP Launcher3's ReorderAlgorithm and CellLayout
// (Apache License 2.0, Copyright The Android Open Source Project).

/** One step in a direction; both zero means "no preference". */
private data class Direction(val dx: Int, val dy: Int)

/** Null when the grid has no room, shown as a rejected drop; item may or may not be on the grid. */
fun HomeGrid.moveTo(item: HomeItem, x: Int, y: Int): HomeGrid? {
    val fitted = item.clampedTo(columns, rows)
    val target = CellRect(x, y, fitted.width, fitted.height)
    if (!allows(target)) return null

    val origin = find(item.id)
    val others = items.filterNot { it.id == item.id }
    val placed = GridItem(fitted, x, y)
    val rearranged = makeRoom(others, target, preferred(origin, x, y), swapInto = origin) ?: return null
    return copy(items = rearranged + placed)
}

data class NearestMove(val x: Int, val y: Int, val grid: HomeGrid)

/** Nearest open cell within radius, searched ring by ring; null when nothing within reach is open. */
fun HomeGrid.moveToNearest(item: HomeItem, x: Int, y: Int, radius: Int): NearestMove? {
    moveTo(item, x, y)?.let { return NearestMove(x, y, it) }
    val fitted = item.clampedTo(columns, rows)
    val lastX = (columns - fitted.width).coerceAtLeast(0)
    val lastY = (rows - fitted.height).coerceAtLeast(0)
    var best: NearestMove? = null
    var bestDistance = Int.MAX_VALUE
    for (ring in 1..radius) {
        // The nearest cell of this ring lies `ring` cells straight off: nothing closer is left.
        if (ring * ring >= bestDistance) break
        for (dy in -ring..ring) {
            for (dx in -ring..ring) {
                if (maxOf(abs(dx), abs(dy)) != ring) continue
                val cx = x + dx
                val cy = y + dy
                val distance = dx * dx + dy * dy
                if (cx !in 0..lastX || cy !in 0..lastY || distance >= bestDistance) continue
                val moved = moveTo(item, cx, cy) ?: continue
                best = NearestMove(cx, cy, moved)
                bestDistance = distance
            }
        }
    }
    return best
}

/** Grows from its own top left, pushing what it grows into; null when that cannot be done. */
fun HomeGrid.resizeWidget(kind: WidgetKind, width: Int, height: Int): HomeGrid? {
    val placed = items.firstOrNull { (it.item as? HomeItem.Widget)?.kind == kind } ?: return null
    return resizeWidgetTo(kind, WidgetBounds(placed.x, placed.y, width, height))
}

/** A left or top handle moves the top left too; pushes outward from the edges that grew. */
fun HomeGrid.resizeWidgetTo(kind: WidgetKind, bounds: WidgetBounds): HomeGrid? {
    val placed = items.firstOrNull { (it.item as? HomeItem.Widget)?.kind == kind } ?: return null
    val widget = placed.item as HomeItem.Widget
    if (bounds.width < 1 || bounds.height < 1) return null
    val target = CellRect(bounds.x, bounds.y, bounds.width, bounds.height)
    if (!allows(target)) return null

    val dx = when {
        bounds.x < placed.x -> -1
        bounds.x + bounds.width > placed.x + widget.width -> 1
        else -> 0
    }
    val dy = when {
        bounds.y < placed.y -> -1
        bounds.y + bounds.height > placed.y + widget.height -> 1
        else -> 0
    }
    val growth = listOf(Direction(dx, dy), Direction(dx, 0), Direction(0, dy))
        .filterNot { it.dx == 0 && it.dy == 0 }
        .distinct()
    val others = items.filterNot { it.id == placed.id }
    val rearranged = makeRoom(others, target, growth, swapInto = null) ?: return null
    val resized = widget.copy(width = bounds.width, height = bounds.height)
    return copy(items = rearranged + GridItem(resized, bounds.x, bounds.y))
}

/** Where a widget sits and how large it is, in cells. */
data class WidgetBounds(val x: Int, val y: Int, val width: Int, val height: Int)

/** [others] with nothing left on [target], or null. Tries the cheapest rearrangement first. */
private fun HomeGrid.makeRoom(
    others: List<GridItem>,
    target: CellRect,
    preferred: List<Direction>,
    swapInto: GridItem?,
): List<GridItem>? {
    val inTheWay = others.filter { it.rect.overlaps(target) }
    if (inTheWay.isEmpty()) return others
    val standing = others - inTheWay.toSet()

    for (direction in preferred) push(standing, inTheWay, target, direction)?.let { return it }
    swap(standing, inTheWay, target, swapInto)?.let { return it }
    for (direction in CARDINALS - preferred.toSet()) push(standing, inTheWay, target, direction)?.let { return it }
    return relocate(standing, inTheWay, target)
}

/** The drag's own direction first, then each of its axes alone, as Launcher3 tries them. */
private fun preferred(origin: GridItem?, x: Int, y: Int): List<Direction> {
    if (origin == null) return emptyList()
    val dx = (x - origin.x).sign
    val dy = (y - origin.y).sign
    if (dx == 0 && dy == 0) return emptyList()
    if (dx == 0 || dy == 0) return listOf(Direction(dx, dy))
    return listOf(Direction(dx, dy), Direction(dx, 0), Direction(0, dy))
}

/** Grows the cluster before each step so nothing ever overlaps; leaving the raster ends it. */
private fun HomeGrid.push(
    standing: List<GridItem>,
    inTheWay: List<GridItem>,
    target: CellRect,
    direction: Direction,
): List<GridItem>? {
    if (direction.dx == 0 && direction.dy == 0) return null
    val cluster = inTheWay.toMutableList()
    val still = standing.toMutableList()

    repeat(columns + rows) {
        var grew = true
        while (grew) {
            grew = false
            val hit = still.firstOrNull { other -> cluster.any { it.shifted(direction).rect.overlaps(other.rect) } }
            if (hit != null) {
                still -= hit
                cluster += hit
                grew = true
            }
        }
        for (index in cluster.indices) cluster[index] = cluster[index].shifted(direction)
        if (cluster.any { !allows(it.rect) }) return null
        if (cluster.none { it.rect.overlaps(target) }) return still + cluster
    }
    return null
}

/** One item in the way, and the cell the dragged one came from has room for it. */
private fun HomeGrid.swap(
    standing: List<GridItem>,
    inTheWay: List<GridItem>,
    target: CellRect,
    swapInto: GridItem?,
): List<GridItem>? {
    val single = inTheWay.singleOrNull() ?: return null
    if (swapInto == null) return null
    val moved = single.copy(x = swapInto.x, y = swapInto.y)
    val rect = moved.rect
    if (!allows(rect) || rect.overlaps(target) || standing.any { it.rect.overlaps(rect) }) return null
    return standing + moved
}

/** Largest first, each to the free spot nearest where it was. */
private fun HomeGrid.relocate(standing: List<GridItem>, inTheWay: List<GridItem>, target: CellRect): List<GridItem>? {
    val result = standing.toMutableList()
    for (placed in inTheWay.sortedByDescending { it.item.width * it.item.height }) {
        val taken = result.map { it.rect } + listOfNotNull(target, reserved)
        var best: GridItem? = null
        var bestDistance = Int.MAX_VALUE
        for (row in 0..rows - placed.item.height) for (column in 0..columns - placed.item.width) {
            val rect = CellRect(column, row, placed.item.width, placed.item.height)
            if (taken.any { it.overlaps(rect) }) continue
            val distance = (column - placed.x) * (column - placed.x) + (row - placed.y) * (row - placed.y)
            if (distance < bestDistance) {
                bestDistance = distance
                best = placed.copy(x = column, y = row)
            }
        }
        result += best ?: return null
    }
    return result
}

private fun GridItem.shifted(direction: Direction) = copy(x = x + direction.dx, y = y + direction.dy)

/** Down first: a home screen fills from the top, so space is likelier below than above. */
private val CARDINALS = listOf(Direction(0, 1), Direction(1, 0), Direction(0, -1), Direction(-1, 0))
