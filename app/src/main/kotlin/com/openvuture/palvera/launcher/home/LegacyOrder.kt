package com.openvuture.palvera.launcher.home

/** Previous build's home format (null = deliberate gap); read only by the migration. */
data class LegacyOrder(val items: List<HomeItem?>) {

    /** Rows grow up to LEGACY_MAX_ROWS to keep items in place; only a full grid loses any. */
    fun toGrid(form: ScreenForm): HomeGrid = convert(form).first

    /** Icons that found no cell are handed to the corner menu, not lost. */
    fun convert(form: ScreenForm): Pair<HomeGrid, List<String>> {
        val columns = form.legacyColumns
        // Built in whole cells, the unit these builds had; the caller scales it to quarters.
        val rows = (form.legacyRows..LEGACY_MAX_ROWS).firstOrNull { arrange(columns, it).second.isEmpty() }
            ?: LEGACY_MAX_ROWS
        val (placed, left) = arrange(columns, rows)
        var grid = HomeGrid(columns, rows, placed)
        val homeless = mutableListOf<String>()
        for (item in left) {
            grid = grid.add(item) ?: grid.also { if (item is HomeItem.Icon) homeless += item.componentKey }
        }
        return grid to homeless
    }

    /** The old rule: each item at the first fit after the previous one, no backfilling. */
    private fun arrange(columns: Int, rows: Int): Pair<List<GridItem>, List<HomeItem>> {
        val taken = BooleanArray(columns * rows)
        val placed = mutableListOf<GridItem>()
        val left = mutableListOf<HomeItem>()
        var cursor = 0
        for (entry in items.dropLastWhile { it == null }) {
            val item = entry?.clampedTo(columns, rows)
            val width = item?.width ?: 1
            val height = item?.height ?: 1
            val start = (cursor until columns * rows).firstOrNull { slot ->
                fits(taken, columns, rows, CellRect(slot % columns, slot / columns, width, height))
            }
            if (start == null) {
                item?.let(left::add)
                continue
            }
            val rect = CellRect(start % columns, start / columns, width, height)
            for (r in rect.y until rect.bottom) for (c in rect.x until rect.right) taken[r * columns + c] = true
            if (item != null) placed += GridItem(item, rect.x, rect.y)
            cursor = start + width
        }
        return placed to left
    }

    companion object {
        private const val GAP = "g"

        /** The most rows the raster of those builds could have. */
        private const val LEGACY_MAX_ROWS = 12

        /** One item per line; `g` is a gap. A line this build cannot read costs that line. */
        fun decode(stored: String?): LegacyOrder = LegacyOrder(
            buildList {
                for (line in stored.orEmpty().split('\n').filter { it.isNotBlank() }) {
                    if (line == GAP) add(null) else HomeItem.decode(line)?.let(::add)
                }
            },
        )

        private fun fits(taken: BooleanArray, columns: Int, rows: Int, rect: CellRect): Boolean {
            if (!rect.fitsIn(columns, rows)) return false
            for (r in rect.y until rect.bottom) for (c in rect.x until rect.right) if (taken[r * columns + c]) return false
            return true
        }
    }
}

/** Old whole-cell raster, read only to convert old layouts. */
internal val ScreenForm.legacyColumns: Int
    get() = when (this) {
        ScreenForm.NarrowPortrait -> 5
        ScreenForm.NarrowLandscape -> 8
        ScreenForm.WidePortrait -> 6
        ScreenForm.WideLandscape -> 8
    }

internal val ScreenForm.legacyRows: Int
    get() = when (this) {
        ScreenForm.NarrowPortrait -> 6
        ScreenForm.NarrowLandscape -> 3
        ScreenForm.WidePortrait -> 6
        ScreenForm.WideLandscape -> 5
    }
