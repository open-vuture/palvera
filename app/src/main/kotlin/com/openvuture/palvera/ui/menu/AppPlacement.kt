package com.openvuture.palvera.ui.menu

import com.openvuture.palvera.data.MenuSettings

/** Snake fill from the button outward so new apps never move placed ones; bottom row one fewer. */
internal class AppPlacement(private val count: Int, private val columns: Int = MenuSettings.APP_COLUMNS) {
    data class Cell(val column: Int, val rowFromBottom: Int)

    private val bottomCount = minOf(count, columns - 1)
    private val aboveCount = count - bottomCount

    val rowsAbove: Int = (aboveCount + columns - 1) / columns

    fun cellOf(index: Int): Cell {
        require(index in 0 until count) { "no app at $index of $count" }
        // The button's own column is the last; the bottom row runs away from it.
        if (index < bottomCount) return Cell(column = columns - 2 - index, rowFromBottom = 0)
        val above = index - bottomCount
        val row = 1 + above / columns
        val step = above % columns
        // Odd rows above start at the far edge, even ones at the button's side.
        val column = if (row % 2 == 1) step else columns - 1 - step
        return Cell(column = column, rowFromBottom = row)
    }
}
