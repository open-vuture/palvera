package com.openvuture.palvera.ui.alphabet

import kotlin.math.floor

/** Always one column, centred on the strip; [topPx] is negative when taller than the strip. */
data class ListLayout(val count: Int, val rowPx: Float, val topPx: Float, val shownPx: Float) {

    val maxScrollPx: Float get() = (count * rowPx - shownPx).coerceAtLeast(0f)

    fun indexAt(fromStripPx: Float, fromTopPx: Float, widthPx: Float, scrollPx: Float): Int? {
        if (fromStripPx !in 0f..widthPx || fromTopPx !in 0f..shownPx) return null
        val row = floor((fromTopPx + scrollPx) / rowPx).toInt()
        return row.takeIf { it in 0 until count }
    }

    companion object {
        /** [roomPx] is the height the list may take, centred on the strip, and at least [stripPx]. */
        fun of(count: Int, stripPx: Float, roomPx: Float, rowPx: Float, minRowPx: Float): ListLayout {
            if (count == 0) return ListLayout(count = 0, rowPx = rowPx, topPx = 0f, shownPx = 0f)
            val room = maxOf(roomPx, stripPx)
            val row = (room / count).coerceIn(minRowPx, rowPx)
            val shown = minOf(row * count, room)
            return ListLayout(count, row, (stripPx - shown) / 2, shown)
        }
    }
}
