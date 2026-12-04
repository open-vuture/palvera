package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.WidgetKind

data class CellRect(val x: Int, val y: Int, val width: Int, val height: Int) {
    val right: Int get() = x + width
    val bottom: Int get() = y + height

    fun overlaps(other: CellRect): Boolean =
        x < other.right && other.x < right && y < other.bottom && other.y < bottom

    fun contains(column: Int, row: Int): Boolean = column in x until right && row in y until bottom

    fun fitsIn(columns: Int, rows: Int): Boolean = x >= 0 && y >= 0 && right <= columns && bottom <= rows
}

data class GridItem(val item: HomeItem, val x: Int, val y: Int) {
    val rect: CellRect get() = CellRect(x, y, item.width, item.height)
    val id: String get() = item.id
}

/** One screen shape's home: a fixed fine raster with stored positions, no overlaps, edits return null. */
data class HomeGrid(
    val columns: Int,
    val rows: Int,
    val items: List<GridItem> = emptyList(),
    /** Cells no item may take (the menu corner); measured per edit, never stored. */
    val reserved: CellRect? = null,
) {
    init {
        require(columns in MIN_SPAN..MAX_SPAN && rows in MIN_SPAN..MAX_SPAN) { "grid out of range: $columns x $rows" }
    }

    fun find(id: String): GridItem? = items.firstOrNull { it.id == id }

    fun contains(id: String): Boolean = find(id) != null

    fun at(column: Int, row: Int): GridItem? = items.firstOrNull { it.rect.contains(column, row) }

    fun widget(kind: WidgetKind): HomeItem.Widget? =
        items.firstNotNullOfOrNull { (it.item as? HomeItem.Widget)?.takeIf { widget -> widget.kind == kind } }

    fun isFree(rect: CellRect, ignoring: String? = null): Boolean =
        allows(rect) && items.none { it.id != ignoring && it.rect.overlaps(rect) }

    /** Closes [corner] unless an item already stands there, or every edit touching it would be refused. */
    fun reserving(corner: CellRect?): HomeGrid =
        copy(reserved = corner?.takeIf { rect -> items.none { it.rect.overlaps(rect) } })

    fun allows(rect: CellRect): Boolean = rect.fitsIn(columns, rows) && reserved?.overlaps(rect) != true

    /** Scales positions and widget spans by [factor]; over-large spans are cut, never thrown on. */
    internal fun scaledBy(factor: Int): HomeGrid = HomeGrid(
        columns = columns * factor,
        rows = rows * factor,
        items = items.map { placed ->
            val item = placed.item
            val scaled = if (item is HomeItem.Widget) {
                item.copy(
                    width = (item.width * factor).coerceAtMost(HomeItem.Widget.MAX_WIDTH),
                    height = (item.height * factor).coerceAtMost(HomeItem.Widget.MAX_HEIGHT),
                )
            } else {
                item
            }
            GridItem(scaled, placed.x * factor, placed.y * factor)
        },
    )

    /** In reading order, so the stored text does not change with the order edits were made in. */
    fun encode(): String = buildString {
        append("$HEADER|$columns,$rows")
        for (placed in items.sortedWith(compareBy({ it.y }, { it.x }))) {
            append(SEPARATOR).append("${placed.x},${placed.y}|").append(placed.item.encode())
        }
    }

    companion object {
        /** Span limits in the grid's own unit; 512 fine cells is past any launcher screen. */
        const val MIN_SPAN = 1
        const val MAX_SPAN = 512

        /** The quarter cells per whole cell of the formats before the fine raster. */
        internal const val LEGACY_SUBDIVISION = 4

        /** `fine` is current; older `grid4` and `grid` are read on their own raster and moved by [onRaster]. */
        private const val HEADER = "fine"
        private val LEGACY_HEADERS = setOf("grid4", "grid")
        private const val WHOLE_CELL_HEADER = "grid"
        private const val SEPARATOR = "\n"

        /** Null without a grid line; an unreadable, outside or overlapping item is skipped alone. */
        fun decode(stored: String?): HomeGrid? {
            val lines = stored.orEmpty().split(SEPARATOR).filter { it.isNotBlank() }
            val header = lines.firstOrNull()?.split('|', ',') ?: return null
            if (header.size != 3 || (header[0] != HEADER && header[0] !in LEGACY_HEADERS)) return null
            val wholeCells = header[0] == WHOLE_CELL_HEADER
            val valid: (Int) -> Boolean = { it in MIN_SPAN..MAX_SPAN }
            val columns = header[1].toIntOrNull()?.takeIf(valid) ?: return null
            val rows = header[2].toIntOrNull()?.takeIf(valid) ?: return null

            var grid = HomeGrid(columns, rows)
            for (line in lines.drop(1)) {
                val placed = decodeItem(line) ?: continue
                if (grid.contains(placed.id) || !grid.isFree(placed.rect)) continue
                grid = grid.copy(items = grid.items + placed)
            }
            return if (wholeCells) grid.scaledBy(LEGACY_SUBDIVISION) else grid
        }

        private fun decodeItem(line: String): GridItem? {
            val bar = line.indexOf('|')
            if (bar <= 0) return null
            val cell = line.substring(0, bar).split(',')
            if (cell.size != 2) return null
            val x = cell[0].toIntOrNull() ?: return null
            val y = cell[1].toIntOrNull() ?: return null
            val item = HomeItem.decode(line.substring(bar + 1)) ?: return null
            return GridItem(item, x, y)
        }
    }
}
