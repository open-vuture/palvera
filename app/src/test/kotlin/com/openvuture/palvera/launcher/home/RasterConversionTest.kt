package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RasterConversionTest {

    private fun widget(native: NativeWidget, width: Int, height: Int) = HomeItem.Widget(WidgetKind.Native(native), width, height)

    private val clock = widget(NativeWidget.Clock, 20, 8)
    private val battery = widget(NativeWidget.Battery, 8, 4)

    @Test
    fun `a grid already on the raster comes back as it is`() {
        val grid = HomeGrid(47, 95, listOf(GridItem(clock, 0, 0)))

        val change = grid.onRaster(47, 95)

        assertSame(grid, change.grid)
        assertTrue(change.moved.isEmpty() && change.dropped.isEmpty())
    }

    @Test
    fun `a quarter-cell layout keeps its share of the board on the fine raster`() {
        // A phone's 5 x 6 raster in quarters: the clock across the full width, top quarter.
        val old = HomeGrid(20, 24, listOf(GridItem(clock, 0, 0), GridItem(battery, 12, 20)))

        val fine = old.onRaster(47, 95).grid

        assertEquals(47 to 95, fine.columns to fine.rows)
        val scaledClock = fine.find(clock.id)!!
        assertEquals(GridItem(clock.copy(width = 47, height = 32), 0, 0), scaledClock)
        // 12/20 of 47 is 28.2, 20/20 is 47; 20/24 of 95 is 79.2, 24/24 is 95.
        val scaledBattery = fine.find(battery.id)!!
        assertEquals(GridItem(battery.copy(width = 19, height = 16), 28, 79), scaledBattery)
    }

    @Test
    fun `neighbours that touched still touch and never overlap`() {
        val left = widget(NativeWidget.Clock, 7, 5)
        val right = widget(NativeWidget.Battery, 6, 5)
        val grid = HomeGrid(20, 24, listOf(GridItem(left, 0, 0), GridItem(right, 7, 0)))

        val fine = grid.onRaster(47, 95).grid

        val a = fine.find(left.id)!!.rect
        val b = fine.find(right.id)!!.rect
        assertEquals(a.right, b.x)
        assertTrue(!a.overlaps(b))
    }

    @Test
    fun `scaling down far enough to collide moves the later item to the nearest free spot`() {
        // On 10 columns both round to nothing, are raised to one cell and collide.
        val first = widget(NativeWidget.Clock, 1, 10)
        val second = widget(NativeWidget.Battery, 1, 10)
        val grid = HomeGrid(100, 10, listOf(GridItem(second, 2, 0), GridItem(first, 0, 0)))

        val change = grid.onRaster(10, 10)

        assertEquals(listOf(second.id), change.moved)
        assertTrue(change.dropped.isEmpty())
        assertEquals(GridItem(first.copy(width = 1, height = 10), 0, 0), change.grid.find(first.id))
        assertEquals(GridItem(second.copy(width = 1, height = 10), 1, 0), change.grid.find(second.id))
    }

    @Test
    fun `an item with no room anywhere is dropped and named, never silently`() {
        val first = widget(NativeWidget.Clock, 1, 1)
        val second = widget(NativeWidget.Battery, 1, 1)
        val grid = HomeGrid(10, 10, listOf(GridItem(first, 0, 0), GridItem(second, 5, 5)))

        val change = grid.onRaster(1, 1)

        assertEquals(listOf(first.id), change.grid.items.map { it.id })
        assertEquals(listOf(second.id), change.dropped)
    }

    @Test
    fun `the outcome does not depend on the stored order`() {
        val items = listOf(GridItem(widget(NativeWidget.Clock, 1, 1), 0, 0), GridItem(widget(NativeWidget.Battery, 1, 1), 3, 0))

        val one = HomeGrid(100, 1, items).onRaster(2, 1).grid
        val other = HomeGrid(100, 1, items.reversed()).onRaster(2, 1).grid

        assertEquals(one.items.toSet(), other.items.toSet())
    }

    @Test
    fun `a widget raised to the minimum at the far edge stays inside`() {
        val sliver = widget(NativeWidget.Timer, 1, 1)
        val grid = HomeGrid(100, 100, listOf(GridItem(sliver, 99, 99)))

        val placed = grid.onRaster(10, 10).grid.items.single()

        assertEquals(9 to 9, placed.x to placed.y)
        assertTrue(placed.rect.fitsIn(10, 10))
    }
}
