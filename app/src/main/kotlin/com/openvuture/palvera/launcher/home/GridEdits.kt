package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.WidgetKind

/** First cell in reading order where it fits; null when full; placed items stay put. */
fun HomeGrid.add(item: HomeItem): HomeGrid? {
    if (contains(item.id)) return this
    val fitted = item.clampedTo(columns, rows)
    val spot = firstFreeSpot(fitted.width, fitted.height) ?: return null
    return copy(items = items + GridItem(fitted, spot.first, spot.second))
}

/** Its cells are simply empty afterwards. Nothing else moves. */
fun HomeGrid.remove(id: String): HomeGrid = copy(items = items.filterNot { it.id == id })

/** Undo after Remove: its own cells if free, else first fit; null when full. */
fun HomeGrid.restore(placed: GridItem): HomeGrid? {
    if (contains(placed.id)) return this
    val fitted = placed.copy(item = placed.item.clampedTo(columns, rows))
    if (isFree(fitted.rect)) return copy(items = items + fitted)
    return add(fitted.item)
}

/** For what does not change where a widget sits or how large it is: its frame, its artwork. */
fun HomeGrid.replaceWidget(kind: WidgetKind, transform: (HomeItem.Widget) -> HomeItem.Widget): HomeGrid = copy(
    items = items.map { placed ->
        val widget = placed.item as? HomeItem.Widget
        if (widget?.kind == kind) placed.copy(item = transform(widget)) else placed
    },
)

/** A widget the host no longer knows is gone. Icons are kept, whatever their app is doing. */
fun HomeGrid.retainWidgets(kinds: Set<WidgetKind>): HomeGrid =
    copy(items = items.filter { (it.item as? HomeItem.Widget)?.kind?.let(kinds::contains) ?: true })

internal fun HomeGrid.firstFreeSpot(width: Int, height: Int): Pair<Int, Int>? {
    for (row in 0..rows - height) for (column in 0..columns - width) {
        if (isFree(CellRect(column, row, width, height))) return column to row
    }
    return null
}

/** A widget never spans more than the raster it is put on. An icon is one cell anyway. */
internal fun HomeItem.clampedTo(columns: Int, rows: Int): HomeItem = when (this) {
    is HomeItem.Icon -> this
    is HomeItem.Widget -> copy(width = width.coerceAtMost(columns), height = height.coerceAtMost(rows))
}
