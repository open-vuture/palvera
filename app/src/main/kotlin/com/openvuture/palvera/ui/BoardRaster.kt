package com.openvuture.palvera.ui

import com.openvuture.palvera.launcher.home.HomeGrid
import kotlin.math.roundToInt

/** Square cells of CELL_DP derived from the measured board, in whole pixels. */
data class BoardRaster(
    val columns: Int,
    val rows: Int,
    val cellPx: Int,
    /** Where cell 0, 0 starts inside the board: half the slack on each axis. */
    val originXPx: Int,
    val originYPx: Int,
) {
    /** One cell in dp at [density]; about [CELL_DP], off only by the pixel rounding. */
    fun cellDp(density: Float): Float = cellPx / density

    companion object {
        /** The interface's 8dp rhythm and about a finger's touch slop; finer cannot be hit. */
        const val CELL_DP = 8f

        /** 48dp, one touch target; per-cell haptics would buzz. */
        const val STEP_CELLS = 6

        fun fitting(widthPx: Int, heightPx: Int, density: Float): BoardRaster {
            val cell = (CELL_DP * density).roundToInt().coerceAtLeast(1)
            val columns = (widthPx / cell).coerceIn(HomeGrid.MIN_SPAN, HomeGrid.MAX_SPAN)
            val rows = (heightPx / cell).coerceIn(HomeGrid.MIN_SPAN, HomeGrid.MAX_SPAN)
            return BoardRaster(
                columns = columns,
                rows = rows,
                cellPx = cell,
                originXPx = ((widthPx - columns * cell) / 2).coerceAtLeast(0),
                originYPx = ((heightPx - rows * cell) / 2).coerceAtLeast(0),
            )
        }
    }
}
