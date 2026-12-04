package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeGridTest {

    private fun icon(key: String) = HomeItem.Icon(key)
    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 4, 2)

    @Test
    fun `a grid survives encoding, positions and all`() {
        val grid = HomeGrid(20, 24, listOf(GridItem(clock, 0, 0), GridItem(icon("com.a/.Main"), 4, 5)))

        assertEquals(grid.items.toSet(), HomeGrid.decode(grid.encode())!!.items.toSet())
        assertEquals(20 to 24, HomeGrid.decode(grid.encode())!!.let { it.columns to it.rows })
    }

    @Test
    fun `a grid stored in whole cells reads as quarters and is written back in the current format`() {
        val old = HomeGrid.decode("grid|5,6\n1,2|w|4,2,1,1,100|native:Clock")!!

        assertEquals(20 to 24, old.columns to old.rows)
        val placed = old.items.single()
        assertEquals(4 to 8, placed.x to placed.y)
        assertEquals(16 to 8, placed.item.width to placed.item.height)
        assertEquals(old, HomeGrid.decode(old.encode()))
        assertEquals(true, old.encode().startsWith("fine|"))
    }

    @Test
    fun `decoding skips what lies outside the raster or on taken cells`() {
        val stored = "grid|4,4\n0,0|i|a\n3,3|i|b\n0,0|i|c\n4,0|i|d\n2,2|w|5,1,1,1,100|native:Clock\nnonsense"

        val grid = HomeGrid.decode(stored)!!

        assertEquals(listOf("a", "b"), grid.items.map { (it.item as HomeItem.Icon).componentKey })
    }

    @Test
    fun `nothing that is not a grid decodes to a grid`() {
        assertNull(HomeGrid.decode(null))
        assertNull(HomeGrid.decode("i|com.a/.Main"))
        assertNull(HomeGrid.decode("grid|0,6"))
        assertNull(HomeGrid.decode("fine|513,40"))
        assertNull(HomeGrid.decode("fine|-1,40"))
        assertNull(HomeGrid.decode("other|5,5"))
    }

    @Test
    fun `every stored raster reads, the fine one and both older ones`() {
        // Quarters that are no whole raster were refused while the user set the raster.
        assertEquals(21 to 24, HomeGrid.decode("grid4|21,24")!!.let { it.columns to it.rows })
        assertEquals(155 to 90, HomeGrid.decode("fine|155,90")!!.let { it.columns to it.rows })
        assertEquals(52 to 24, HomeGrid.decode("grid|13,6")!!.let { it.columns to it.rows })
    }

    @Test
    fun `a removed widget comes back to its own cells, decoration and all`() {
        val framed = clock.copy(showBackground = true, showBorder = false, backgroundOpacity = 0.6f)
        val placed = GridItem(framed, 1, 3)
        val grid = HomeGrid(5, 6, listOf(placed, GridItem(icon("a"), 0, 0)))

        val restored = grid.remove(placed.id).restore(placed)!!

        assertEquals(placed, restored.find(placed.id))
    }

    @Test
    fun `a restore whose cells were taken meanwhile takes the first free spot, or none`() {
        val placed = GridItem(clock, 0, 0)
        val taken = HomeGrid(5, 6, listOf(GridItem(icon("a"), 1, 0)))
        assertEquals(GridItem(clock, 0, 1), taken.restore(placed)!!.find(placed.id))

        val full = HomeGrid(2, 2, listOf(GridItem(icon("a"), 0, 0)))
        assertNull(full.restore(GridItem(HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 2, 2), 0, 0)))
    }

    @Test
    fun `a restore onto a smaller raster shrinks the widget to fit and keeps its corner where it can`() {
        val wide = GridItem(HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 5, 3), 0, 0)
        val restored = HomeGrid(3, 2, emptyList()).restore(wide)!!.find(wide.id)!!

        assertEquals(0, restored.x)
        assertEquals(0, restored.y)
        assertEquals(3, (restored.item as HomeItem.Widget).width)
        assertEquals(2, (restored.item as HomeItem.Widget).height)
    }

    @Test
    fun `a restore of a widget that is already there changes nothing`() {
        val placed = GridItem(clock, 2, 3)
        val grid = HomeGrid(5, 6, listOf(placed))

        assertEquals(grid, grid.restore(GridItem(clock, 0, 0)))
    }

    @Test
    fun `adding fills the first free cell in reading order`() {
        val grid = HomeGrid(3, 2, listOf(GridItem(icon("a"), 0, 0), GridItem(icon("b"), 2, 0)))

        val added = grid.add(icon("c"))!!

        assertEquals(GridItem(icon("c"), 1, 0), added.find(icon("c").id))
    }

    @Test
    fun `a widget goes where it fits whole and is clamped to the raster`() {
        val grid = HomeGrid(3, 3, listOf(GridItem(icon("a"), 0, 0)))

        val added = grid.add(clock)!!

        assertEquals(GridItem(clock.copy(width = 3), 0, 1), added.find(clock.id))
    }

    @Test
    fun `adding to a full grid is refused, adding twice changes nothing`() {
        val full = HomeGrid(2, 2, listOf(icon("a"), icon("b"), icon("c"), icon("d")).mapIndexed { i, it -> GridItem(it, i % 2, i / 2) })

        assertNull(full.add(icon("e")))
        assertEquals(full, full.add(icon("a")))
    }

    @Test
    fun `removing leaves the cell empty and moves nothing`() {
        val grid = HomeGrid(3, 2, listOf(GridItem(icon("a"), 0, 0), GridItem(icon("b"), 1, 0), GridItem(icon("c"), 2, 0)))

        val removed = grid.remove(icon("b").id)

        assertEquals(listOf(GridItem(icon("a"), 0, 0), GridItem(icon("c"), 2, 0)), removed.items)
    }

    @Test
    fun `dead widgets go, icons stay`() {
        val app = HomeItem.Widget(WidgetKind.App(4), 2, 1)
        val grid = HomeGrid(4, 4, listOf(GridItem(icon("a"), 0, 0), GridItem(app, 0, 1), GridItem(clock, 0, 2)))

        val retained = grid.retainWidgets(setOf(clock.kind))

        assertEquals(listOf(icon("a").id, clock.id), retained.items.map { it.id })
    }
}
