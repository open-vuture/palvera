package com.openvuture.palvera.ui

import com.openvuture.palvera.launcher.home.CellRect
import com.openvuture.palvera.launcher.home.HomeItem
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSizingTest {

    @Test
    fun `a provider's minimum is rounded up to whole cells`() {
        // 110dp is thirteen and three quarter cells: thirteen would draw it below its minimum.
        assertEquals(WidgetCells(14, 14), widgetCellsFor(110, 110, CELL_DP, columns = 47, rows = 95))
        assertEquals(WidgetCells(5, 5), widgetCellsFor(40, 40, CELL_DP, columns = 47, rows = 95))
    }

    @Test
    fun `a provider that declares nothing gets a four by two widget's size`() {
        // 250 x 110dp, the platform's size for four by two launcher cells.
        assertEquals(WidgetCells(32, 14), widgetCellsFor(0, 0, CELL_DP, columns = 47, rows = 95))
    }

    @Test
    fun `a new widget arrives whole on the screen it is added on`() {
        assertEquals(WidgetCells(47, 40), widgetCellsFor(700, 320, CELL_DP, columns = 47, rows = 40))
    }

    @Test
    fun `a resize stops at the widget's minimum and the stored range`() {
        val minimum = WidgetCells(5, 5)

        assertEquals(minimum, clampWidgetSize(WidgetCells(1, 1), minimum))
        assertEquals(
            WidgetCells(HomeItem.Widget.MAX_WIDTH, HomeItem.Widget.MAX_HEIGHT),
            clampWidgetSize(WidgetCells(999, 999), minimum),
        )
    }

    @Test
    fun `no widget may be made smaller than the floor in dp, whatever its provider allows`() {
        assertEquals(WidgetCells(5, 5), widgetMinimumCellsFor(0, 0, CELL_DP))
        assertEquals(WidgetCells(5, 5), widgetMinimumCellsFor(16, 24, CELL_DP))
        assertEquals(WidgetCells(23, 14), widgetMinimumCellsFor(180, 110, CELL_DP))
    }

    @Test
    fun `the button's corner covers every cell it touches, beside the raster's margin`() {
        // 21px cells starting 3px in: the button from 300,500 to 400,600px.
        val raster = BoardRaster(columns = 20, rows = 30, cellPx = 21, originXPx = 3, originYPx = 3)
        val corner = ReservedCorner(left = 300f, top = 500f, right = 400f, bottom = 600f)

        // Cells 14 (297..318px) through 18 (381..402px), rows 23 (486..507px) through 28.
        assertEquals(CellRect(14, 23, 5, 6), corner.rectIn(raster))
        assertEquals(null, ReservedCorner(0f, 0f, 0f, 0f).rectIn(raster))
    }

    private companion object {
        const val CELL_DP = 8f
    }
}
