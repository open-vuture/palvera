package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoveToNearestTest {

    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 18, 6)

    /** A 20 x 40 board with the menu button's corner closed at the bottom right. */
    private val board = HomeGrid(20, 40, listOf(GridItem(clock, 1, 2)))
        .reserving(CellRect(16, 36, 4, 4))

    @Test
    fun `an open cell is taken as it is`() {
        val moved = board.moveToNearest(clock, 1, 10, radius = 16)!!

        assertEquals(1 to 10, moved.x to moved.y)
    }

    @Test
    fun `a wide widget pulled onto the closed corner lands right above it`() {
        // Bottom row for a 6-high widget is 34; its right end would run into the corner's columns.
        val moved = board.moveToNearest(clock, 1, 34, radius = 16)!!

        assertEquals(1 to 30, moved.x to moved.y)
        assertEquals(1 to 30, moved.grid.find(clock.id)!!.let { it.x to it.y })
    }

    @Test
    fun `nothing open within reach refuses the drop`() {
        assertNull(board.moveToNearest(clock, 1, 34, radius = 2))
    }
}
