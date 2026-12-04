package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.WidgetKind

/** Last reader of the two old preset formats; delete when nobody can still have them stored. */
object LegacyLayout {

    /** What a phone's five columns left beside the one-column rail. */
    const val WALL_WIDGET_WIDTH = 4

    private const val FREE_GRID = "FreeGrid"

    fun convert(
        preset: String?,
        freeIcons: Set<String>?,
        railIcons: Set<String>?,
        widgets: Set<String>?,
    ): LegacyOrder? {
        if (freeIcons == null && railIcons == null && widgets == null) return null
        return if (preset == FREE_GRID) fromFreeGrid(freeIcons.orEmpty()) else fromWall(railIcons.orEmpty(), widgets.orEmpty())
    }

    private fun fromFreeGrid(entries: Set<String>): LegacyOrder {
        // An app placed twice keeps its first place: an order holds every item once.
        val icons = entries.mapNotNull(::decodeIcon)
            .sortedWith(compareBy({ it.row }, { it.column }))
            .distinctBy { it.key }
        val columns = (icons.maxOfOrNull { it.column } ?: 0) + 1

        val items = mutableListOf<HomeItem?>()
        var next = 0
        for (icon in icons) {
            val slot = icon.row * columns + icon.column
            repeat(slot - next) { items += null }
            items += HomeItem.Icon(icon.key)
            next = slot + 1
        }
        return LegacyOrder(items)
    }

    private fun fromWall(railEntries: Set<String>, widgetEntries: Set<String>): LegacyOrder {
        val widgets = widgetEntries.mapNotNull(::decodeWidget).sortedBy { it.first }.map { it.second }
        val rail = railEntries.mapNotNull(::decodeIcon).sortedBy { it.row }.distinctBy { it.key }.map { HomeItem.Icon(it.key) }
        return LegacyOrder(widgets + rail)
    }

    private data class OldIcon(val key: String, val column: Int, val row: Int)

    /** `key@column,row`, the free grid's and the rail's format. */
    private fun decodeIcon(entry: String): OldIcon? {
        val at = entry.lastIndexOf('@')
        if (at <= 0) return null
        val coordinates = entry.substring(at + 1).split(',')
        if (coordinates.size != 2) return null
        val column = coordinates[0].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        val row = coordinates[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return OldIcon(entry.substring(0, at), column, row)
    }

    /** `kind@row,height,background,border[,scale]` or the old six-field shape; returns row and widget. */
    private fun decodeWidget(entry: String): Pair<Int, HomeItem.Widget>? {
        val at = entry.lastIndexOf('@')
        if (at <= 0) return null
        val kind = WidgetKind.decode(entry.substring(0, at)) ?: return null
        val fields = entry.substring(at + 1).split(',').map { it.toIntOrNull() ?: return null }

        val (row, height, background, border) = when (fields.size) {
            4, 5 -> fields
            6 -> listOf(fields[1], fields[3], fields[4], fields[5])
            else -> return null
        }
        // Whole cells, the unit these builds had: scaled by four later, it must still fit.
        if (row < 0 || height !in HomeItem.Widget.MIN_SPAN..HomeItem.Widget.MAX_HEIGHT / HomeGrid.LEGACY_SUBDIVISION) return null
        val scale = if (fields.size == 5) {
            (fields[4] / 100f).coerceIn(HomeItem.Widget.MIN_IMAGE_SCALE, HomeItem.Widget.MAX_IMAGE_SCALE)
        } else {
            HomeItem.Widget.DEFAULT_IMAGE_SCALE
        }
        return row to HomeItem.Widget(kind, WALL_WIDGET_WIDTH, height, background != 0, border != 0, scale)
    }
}
