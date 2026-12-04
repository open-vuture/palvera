package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReorderTest {

    private fun icon(key: String) = HomeItem.Icon(key)
    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 2, 2)

    private fun HomeGrid.cellOf(key: String): Pair<Int, Int> = find(icon(key).id)!!.let { it.x to it.y }

    /** Every item inside the raster, none on top of another. */
    private fun HomeGrid.assertValid() {
        items.forEach { check(it.rect.fitsIn(columns, rows)) { "$it outside" } }
        items.forEachIndexed { i, a -> items.drop(i + 1).forEach { b -> check(!a.rect.overlaps(b.rect)) { "$a on $b" } } }
    }

    @Test
    fun `a drop on an empty cell lands exactly there and moves nothing else`() {
        val grid = HomeGrid(5, 6, listOf(GridItem(icon("a"), 0, 0), GridItem(icon("b"), 1, 0)))

        val moved = grid.moveTo(icon("a"), 3, 4)!!

        assertEquals(3 to 4, moved.cellOf("a"))
        assertEquals(1 to 0, moved.cellOf("b"))
    }

    @Test
    fun `what is in the way is pushed along the drag`() {
        // a b c . .  -> drag a onto b, on a grid two rows deep: b and c shift right by one.
        val grid = HomeGrid(5, 2, listOf(GridItem(icon("a"), 0, 0), GridItem(icon("b"), 1, 0), GridItem(icon("c"), 2, 0)))

        val moved = grid.moveTo(icon("a"), 1, 0)!!

        assertEquals(1 to 0, moved.cellOf("a"))
        assertEquals(2 to 0, moved.cellOf("b"))
        assertEquals(3 to 0, moved.cellOf("c"))
        moved.assertValid()
    }

    @Test
    fun `a push that would leave the raster gives way to a swap`() {
        // a b  -> drag a onto b at the right edge: b cannot be pushed right, so it takes a's cell.
        val grid = HomeGrid(2, 2, listOf(GridItem(icon("a"), 0, 0), GridItem(icon("b"), 1, 0), GridItem(icon("c"), 1, 1)))

        val moved = grid.moveTo(icon("a"), 1, 0)!!

        assertEquals(1 to 0, moved.cellOf("a"))
        assertEquals(0 to 0, moved.cellOf("b"))
        assertEquals(1 to 1, moved.cellOf("c"))
    }

    @Test
    fun `a widget dropped over icons moves them to the nearest room`() {
        val grid = HomeGrid(
            4,
            4,
            listOf(GridItem(clock, 2, 2), GridItem(icon("a"), 0, 0), GridItem(icon("b"), 1, 1)),
        )

        val moved = grid.moveTo(clock, 0, 0)!!

        assertEquals(GridItem(clock, 0, 0), moved.find(clock.id))
        moved.assertValid()
        assertEquals(3, moved.items.size)
    }

    @Test
    fun `a full grid refuses a drop that would need room it does not have`() {
        val items = (0 until 4).map { GridItem(icon("$it"), it % 2, it / 2) }
        val grid = HomeGrid(2, 2, items)
        val newcomer = icon("new")

        assertNull(grid.moveTo(newcomer, 0, 0))
        assertNull(grid.moveTo(clock, 0, 0))
    }

    @Test
    fun `a drop past the raster is refused`() {
        val grid = HomeGrid(3, 3, listOf(GridItem(clock, 0, 0)))

        assertNull(grid.moveTo(clock, 2, 0))
    }

    @Test
    fun `growing a widget pushes what is beside it`() {
        // Grid: row 0 "c c a .", row 1 "c c . ."
        val grid = HomeGrid(4, 2, listOf(GridItem(clock, 0, 0), GridItem(icon("a"), 2, 0)))

        val grown = grid.resizeWidget(clock.kind, 3, 2)!!

        assertEquals(3, grown.widget(clock.kind)!!.width)
        assertEquals(3 to 0, grown.cellOf("a"))
        grown.assertValid()
    }

    @Test
    fun `a widget cannot grow past the raster or over what cannot move`() {
        val full = HomeGrid(3, 2, listOf(GridItem(clock, 0, 0), GridItem(icon("a"), 2, 0), GridItem(icon("b"), 2, 1)))

        assertNull(full.resizeWidget(clock.kind, 3, 2))
        assertNull(full.resizeWidget(clock.kind, 2, 3))
    }

    @Test
    fun `shrinking a widget leaves everything else where it was`() {
        val grid = HomeGrid(4, 2, listOf(GridItem(clock, 0, 0), GridItem(icon("a"), 2, 0)))

        val shrunk = grid.resizeWidget(clock.kind, 1, 1)!!

        assertEquals(2 to 0, shrunk.cellOf("a"))
        assertEquals(1, shrunk.widget(clock.kind)!!.height)
    }
}
