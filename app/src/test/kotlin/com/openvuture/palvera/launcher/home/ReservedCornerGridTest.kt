package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReservedCornerGridTest {

    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 4, 4)
    private val corner = CellRect(16, 20, 4, 4)

    @Test
    fun `nothing is moved or resized onto the closed corner`() {
        val grid = HomeGrid(20, 24, listOf(GridItem(clock, 0, 0))).reserving(corner)

        assertNull(grid.moveTo(clock, 16, 20))
        assertNull(grid.resizeWidgetTo(clock.kind, WidgetBounds(0, 0, 20, 24)))
        assertNotNull(grid.moveTo(clock, 0, 20))
    }

    @Test
    fun `a push never shoves a widget under the button`() {
        val battery = HomeItem.Widget(WidgetKind.Native(NativeWidget.Battery), 4, 4)
        val grid = HomeGrid(20, 24, listOf(GridItem(clock, 12, 16), GridItem(battery, 12, 20))).reserving(corner)

        val moved = grid.moveTo(clock, 12, 20)!!
        moved.items.forEach { assertEquals(false, it.rect.overlaps(corner)) }
    }

    @Test
    fun `a corner a widget already stands on stays open, so that widget can still be edited`() {
        val grid = HomeGrid(20, 24, listOf(GridItem(clock, 16, 20))).reserving(corner)

        assertNull(grid.reserved)
        assertNotNull(grid.resizeWidgetTo(clock.kind, WidgetBounds(16, 18, 4, 6)))
    }
}
