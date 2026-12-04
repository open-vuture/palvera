package com.openvuture.palvera.launcher.home

import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppWidgetIdsTest {

    private fun app(id: Int) = HomeItem.Widget(WidgetKind.App(id), 2, 2)
    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 2, 2)
    private fun grid(vararg items: GridItem) = HomeGrid(5, 6, items.toList())

    @Test
    fun `ids are collected from every stored grid`() {
        val layouts = HomeLayouts(
            mapOf(
                ScreenForm.NarrowPortrait to grid(GridItem(app(1), 0, 0), GridItem(clock, 2, 0)),
                ScreenForm.WideLandscape to grid(GridItem(app(2), 0, 0)),
            ),
        )

        assertEquals(setOf(1, 2), layouts.appWidgetIds())
    }

    @Test
    fun `an id another shape still holds has not disappeared`() {
        val before = HomeLayouts(
            mapOf(
                ScreenForm.NarrowPortrait to grid(GridItem(app(1), 0, 0)),
                ScreenForm.WidePortrait to grid(GridItem(app(1), 0, 0)),
            ),
        )
        val after = before.edit(ScreenForm.NarrowPortrait) { it.remove(app(1).id) }!!

        assertEquals(emptySet<Int>(), disappearedAppWidgetIds(before, after))
    }

    @Test
    fun `removing the last holder gives the id back`() {
        val before = HomeLayouts(mapOf(ScreenForm.NarrowLandscape to grid(GridItem(app(7), 0, 0))))
        val after = before.edit(ScreenForm.NarrowLandscape) { it.remove(app(7).id) }!!

        assertEquals(setOf(7), disappearedAppWidgetIds(before, after))
    }

    @Test
    fun `an id added by the edit is never counted as gone`() {
        val before = HomeLayouts()
        val after = before.edit(ScreenForm.NarrowPortrait) { it.add(app(3)) }!!

        assertEquals(emptySet<Int>(), disappearedAppWidgetIds(before, after))
    }

    @Test
    fun `an empty host answer is not trusted while app widgets are stored`() {
        val stored = HomeLayouts(mapOf(ScreenForm.NarrowPortrait to grid(GridItem(app(1), 0, 0))))

        assertNull(trustedLiveIds(emptySet(), stored))
        assertNull(trustedLiveIds(null, stored))
        assertEquals(setOf(2), trustedLiveIds(setOf(2), stored))
        assertEquals(emptySet<Int>(), trustedLiveIds(emptySet(), HomeLayouts()))
    }
}
