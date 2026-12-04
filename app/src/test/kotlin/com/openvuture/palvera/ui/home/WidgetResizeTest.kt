package com.openvuture.palvera.ui.home

import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.WidgetBounds
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetResizeTest {

    private val board = ResizeLimits(minWidth = 2, minHeight = 1, columns = 5, rows = 12)
    private val start = WidgetBounds(x = 1, y = 2, width = 3, height = 2)

    @Test
    fun `the right edge grows the width and stops at the raster`() {
        assertEquals(WidgetBounds(1, 2, 4, 2), resizedBounds(start, ResizeHandle.Right, 3, 0, board))
    }

    @Test
    fun `the left edge moves the top left and keeps the right edge where it was`() {
        assertEquals(WidgetBounds(0, 2, 4, 2), resizedBounds(start, ResizeHandle.Left, -1, 0, board))
    }

    @Test
    fun `the left edge cannot shrink below the minimum`() {
        assertEquals(WidgetBounds(2, 2, 2, 2), resizedBounds(start, ResizeHandle.Left, 5, 0, board))
    }

    @Test
    fun `a corner moves both of its edges`() {
        assertEquals(WidgetBounds(0, 1, 4, 3), resizedBounds(start, ResizeHandle.TopLeft, -1, -1, board))
    }

    @Test
    fun `a board taller than the stored range caps the height at the stored maximum`() {
        val tall = WidgetBounds(0, 0, 2, 1)
        val tallBoard = board.copy(rows = HomeItem.Widget.MAX_HEIGHT + 10)
        assertEquals(HomeItem.Widget.MAX_HEIGHT, resizedBounds(tall, ResizeHandle.Bottom, 0, HomeItem.Widget.MAX_HEIGHT + 5, tallBoard).height)
    }

    @Test
    fun `the top edge stops at the top of the raster`() {
        assertEquals(WidgetBounds(1, 0, 3, 4), resizedBounds(start, ResizeHandle.Top, 0, -5, board))
    }

    @Test
    fun `a provider minimum stops the left handle with the right edge where it was`() {
        val wide = ResizeLimits(minWidth = 3, minHeight = 1, columns = 5, rows = 12)
        assertEquals(WidgetBounds(1, 2, 3, 2), resizedBounds(start, ResizeHandle.Left, 2, 0, wide))
    }
}
