package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Test

class LegacyOrderTest {

    private fun icon(key: String) = HomeItem.Icon(key)
    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 4, 2)

    @Test
    fun `the old order reads gaps as empty cells`() {
        val order = LegacyOrder.decode("i|a\ng\ni|b\nnonsense")

        assertEquals(listOf(icon("a"), null, icon("b")), order.items)
    }

    @Test
    fun `positions are where the old order put them, gaps left empty`() {
        val grid = LegacyOrder(listOf(clock, icon("a"), null, icon("b"))).toGrid(ScreenForm.NarrowPortrait)

        // 5 columns: clock 0..3 rows 0-1, a beside it, gap under a, b on the next row.
        assertEquals(GridItem(clock, 0, 0), grid.find(clock.id))
        assertEquals(GridItem(icon("a"), 4, 0), grid.find(icon("a").id))
        assertEquals(GridItem(icon("b"), 0, 2), grid.find(icon("b").id))
    }

    @Test
    fun `an order longer than the default rows gets the rows it needs`() {
        // 40 icons on 5 columns is 8 rows, more than the default 6.
        val grid = LegacyOrder((0 until 40).map { icon("$it") }).toGrid(ScreenForm.NarrowPortrait)

        assertEquals(8, grid.rows)
        assertEquals(40, grid.items.size)
        assertEquals(GridItem(icon("39"), 4, 7), grid.find(icon("39").id))
    }
}
