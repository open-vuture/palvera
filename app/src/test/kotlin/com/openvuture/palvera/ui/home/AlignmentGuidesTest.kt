package com.openvuture.palvera.ui.home

import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlignmentGuidesTest {

    private fun widget(id: Int, x: Int, y: Int, width: Int, height: Int, halfRight: Boolean = false) =
        GridItem(HomeItem.Widget(WidgetKind.App(id), width, height, halfCellRight = halfRight), x, y)

    @Test
    fun `a left edge near another widget's left edge snaps onto it`() {
        val lines = axisLines(listOf(widget(1, 3, 0, 20, 4)), count = 48, horizontal = true)
        assertEquals(AxisPlace(3, half = false), snapAxis(4.2f, length = 15, count = 48, lines, reach = 1.5f))
    }

    @Test
    fun `an odd width on an even board centres on a half cell`() {
        val lines = axisLines(emptyList(), count = 48, horizontal = true)
        // 48 / 2 - 21 / 2 = 13.5
        assertEquals(AxisPlace(13, half = true), snapAxis(13f, length = 21, count = 48, lines, reach = 1.5f))
    }

    @Test
    fun `a left edge lines up with a neighbour that sits on a half cell`() {
        val lines = axisLines(listOf(widget(1, 13, 0, 21, 4, halfRight = true)), count = 48, horizontal = true)
        assertEquals(AxisPlace(13, half = true), snapAxis(14f, length = 10, count = 48, lines, reach = 1.5f))
    }

    @Test
    fun `out of reach of every line the start rounds to a whole cell`() {
        val lines = axisLines(listOf(widget(1, 3, 0, 20, 4)), count = 48, horizontal = true)
        assertEquals(AxisPlace(30, half = false), snapAxis(29.6f, length = 4, count = 48, lines, reach = 1.5f))
    }

    @Test
    fun `a line that would push the widget past the board is not offered`() {
        val lines = axisLines(listOf(widget(1, 40, 0, 8, 4)), count = 48, horizontal = true)
        // Aligning the 12-wide widget's start to x = 40 would end at 52; the end line at 48 is offered instead.
        assertEquals(AxisPlace(36, half = false), snapAxis(39.8f, length = 12, count = 48, lines, reach = 1.5f).let { snapped ->
            assertTrue(snapped.cell + 12 <= 48)
            snapped
        })
    }

    @Test
    fun `two widgets with the same left edge show one start guide`() {
        val others = listOf(widget(1, 3, 0, 20, 4))
        val guides = guidesFor(AxisPlace(3, false), AxisPlace(10, false), 15, 4, others, columns = 48, rows = 80)
        assertEquals(listOf(Guide(3f, GuideEdge.Start)), guides.vertical)
        assertTrue(guides.horizontal.isEmpty())
    }

    @Test
    fun `same width and edge give start, centre and end guides`() {
        val others = listOf(widget(1, 3, 0, 20, 4))
        val guides = guidesFor(AxisPlace(3, false), AxisPlace(10, false), 20, 4, others, columns = 48, rows = 80)
        assertEquals(
            listOf(Guide(3f, GuideEdge.Start), Guide(13f, GuideEdge.Centre), Guide(23f, GuideEdge.End)),
            guides.vertical,
        )
    }
}
