package com.openvuture.palvera.launcher.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutsTest {

    private fun icon(key: String) = HomeItem.Icon(key)

    @Test
    fun `the four shapes are told apart by the window`() {
        assertEquals(ScreenForm.NarrowPortrait, ScreenForm.of(411f, 914f))
        assertEquals(ScreenForm.NarrowLandscape, ScreenForm.of(914f, 411f))
        assertEquals(ScreenForm.WidePortrait, ScreenForm.of(673f, 841f))
        assertEquals(ScreenForm.WideLandscape, ScreenForm.of(1280f, 800f))
    }

    @Test
    fun `a shape with nothing anywhere starts empty`() {
        val grid = HomeLayouts().activeFor(ScreenForm.WideLandscape)

        assertTrue(grid.items.isEmpty())
    }

    @Test
    fun `landscape never shows what portrait holds`() {
        val portrait = HomeGrid(20, 24, listOf(GridItem(icon("a"), 0, 0)))
        val layouts = HomeLayouts(mapOf(ScreenForm.NarrowPortrait to portrait))

        assertTrue(layouts.activeFor(ScreenForm.NarrowLandscape).items.isEmpty())
        assertTrue(layouts.activeFor(ScreenForm.WideLandscape).items.isEmpty())
        assertEquals(GridItem(icon("a"), 0, 0), layouts.activeFor(ScreenForm.WidePortrait).find(icon("a").id))
    }

    @Test
    fun `the split stores the seed a shape showed before, so nothing moves on the update`() {
        val portrait = HomeGrid(20, 24, listOf(GridItem(icon("a"), 0, 0), GridItem(icon("b"), 16, 20)))
        val layouts = HomeLayouts(mapOf(ScreenForm.NarrowPortrait to portrait)).withFormerSeedsStored()

        val landscape = layouts.grids[ScreenForm.NarrowLandscape]!!

        // Stored as it was shown: the portrait grid itself, which the board scales onto its raster.
        assertEquals(portrait, landscape)
        assertEquals(portrait, layouts.grids[ScreenForm.NarrowPortrait])
        assertEquals(HomeLayouts(), HomeLayouts().withFormerSeedsStored())
    }

    @Test
    fun `an edit on a seeded shape stores it, and only that shape`() {
        val layouts = HomeLayouts(mapOf(ScreenForm.NarrowPortrait to HomeGrid(5, 6, listOf(GridItem(icon("a"), 0, 0)))))

        val edited = layouts.edit(ScreenForm.WidePortrait) { it.moveTo(icon("a"), 3, 3) }!!

        assertEquals(GridItem(icon("a"), 3, 3), edited.grids[ScreenForm.WidePortrait]!!.find(icon("a").id))
        assertEquals(GridItem(icon("a"), 0, 0), edited.activeFor(ScreenForm.NarrowPortrait).find(icon("a").id))
    }

    @Test
    fun `a refused edit stores nothing, not even the seed`() {
        val layouts = HomeLayouts(mapOf(ScreenForm.NarrowPortrait to HomeGrid(5, 6)))

        assertNull(layouts.edit(ScreenForm.WidePortrait) { null })
    }

    @Test
    fun `an edit everywhere reaches every stored grid`() {
        val layouts = HomeLayouts(
            mapOf(
                ScreenForm.NarrowPortrait to HomeGrid(5, 6, listOf(GridItem(icon("a"), 0, 0))),
                ScreenForm.WideLandscape to HomeGrid(8, 5, listOf(GridItem(icon("a"), 1, 1))),
            ),
        )

        val cleared = layouts.updateAll { it.remove(icon("a").id) }

        ScreenForm.entries.forEach { assertTrue(cleared.activeFor(it).items.isEmpty()) }
    }
}
