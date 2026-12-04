package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutBookTest {

    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 2, 2)
    private val player = HomeItem.Widget(WidgetKind.App(7), 4, 2)
    private fun app(id: Int) = HomeItem.Widget(WidgetKind.App(id), 2, 2)
    private fun layouts(vararg items: GridItem) =
        HomeLayouts(mapOf(ScreenForm.NarrowPortrait to HomeGrid(5, 6, items.toList())))

    private val one = LayoutOwner.Wallpaper("one")
    private val two = LayoutOwner.Wallpaper("two")

    @Test
    fun `each wallpaper shows its own layout`() {
        val book = LayoutBook(
            default = layouts(),
            byWallpaper = mapOf("one" to layouts(GridItem(clock, 0, 0), GridItem(player, 0, 3)), "two" to layouts(GridItem(player, 1, 4))),
        )

        assertEquals(2, book.layoutsFor(one).activeFor(ScreenForm.NarrowPortrait).items.size)
        assertEquals(listOf(GridItem(player, 1, 4)), book.layoutsFor(two).activeFor(ScreenForm.NarrowPortrait).items)
    }

    @Test
    fun `an edit changes only the layout of the wallpaper it was made on`() {
        val book = LayoutBook(byWallpaper = mapOf("one" to layouts(GridItem(clock, 0, 0)), "two" to layouts(GridItem(clock, 0, 0))))

        val moved = book.update(one) { it.edit(ScreenForm.NarrowPortrait) { grid -> grid.moveTo(clock, 2, 3) }!! }

        assertEquals(GridItem(clock, 2, 3), moved.layoutsFor(one).activeFor(ScreenForm.NarrowPortrait).items.single())
        assertEquals(GridItem(clock, 0, 0), moved.layoutsFor(two).activeFor(ScreenForm.NarrowPortrait).items.single())
    }

    @Test
    fun `a new wallpaper starts as a copy of the layout that was showing`() {
        val book = LayoutBook(default = layouts(), byWallpaper = mapOf("one" to layouts(GridItem(clock, 1, 1))))

        val seeded = book.seed(next = two, previous = one)

        assertTrue(seeded.hasOwn(two))
        assertEquals(seeded.layoutsFor(one), seeded.layoutsFor(two))
    }

    @Test
    fun `a wallpaper that has a layout keeps it when it comes back`() {
        val book = LayoutBook(byWallpaper = mapOf("one" to layouts(GridItem(clock, 1, 1)), "two" to layouts(GridItem(player, 0, 0))))

        assertEquals(book, book.seed(next = two, previous = one))
    }

    @Test
    fun `a wallpaper without a layout shows the default`() {
        val book = LayoutBook(default = layouts(GridItem(clock, 3, 3)))

        assertFalse(book.hasOwn(one))
        assertEquals(book.default, book.layoutsFor(one))
    }

    @Test
    fun `forgetting a wallpaper hands back only the widgets no other layout holds`() {
        val book = LayoutBook(
            default = layouts(GridItem(app(7), 0, 0)),
            byWallpaper = mapOf("one" to layouts(GridItem(app(7), 0, 0), GridItem(app(8), 2, 0))),
        )

        val after = book.forget("one")

        assertFalse(after.hasOwn(one))
        assertEquals(setOf(8), disappearedAppWidgetIds(book, after))
    }

    @Test
    fun `a widget shared by a copied layout is not released when one copy drops it`() {
        val book = LayoutBook(byWallpaper = mapOf("one" to layouts(GridItem(app(5), 0, 0)))).seed(two, one)

        val after = book.update(two) { it.edit(ScreenForm.NarrowPortrait) { grid -> grid.remove(app(5).id) }!! }

        assertEquals(emptySet<Int>(), disappearedAppWidgetIds(book, after))
    }
}
