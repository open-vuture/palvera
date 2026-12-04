package com.openvuture.palvera.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.HomeLayouts
import com.openvuture.palvera.launcher.home.LayoutBook
import com.openvuture.palvera.launcher.home.ScreenForm
import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutBookStorageTest {

    private val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 2, 2)
    private fun layouts(x: Int) = HomeLayouts(
        mapOf(
            ScreenForm.NarrowPortrait to HomeGrid(20, 24, listOf(GridItem(clock, x, 0))),
            ScreenForm.WideLandscape to HomeGrid(32, 20, listOf(GridItem(clock, x, 1))),
        ),
    )

    @Test
    fun `the default and every wallpaper's layout survive a write and a read`() {
        val book = LayoutBook(default = layouts(0), byWallpaper = mapOf("a1b2" to layouts(1), "c3d4" to layouts(3)))
        val prefs = mutablePreferencesOf()

        prefs.writeLayoutBook(book)

        assertEquals(book, readLayoutBook(prefs))
    }

    @Test
    fun `a forgotten wallpaper leaves no keys behind`() {
        val prefs = mutablePreferencesOf()
        prefs.writeLayoutBook(LayoutBook(default = layouts(0), byWallpaper = mapOf("a1b2" to layouts(1))))

        prefs.writeLayoutBook(LayoutBook(default = layouts(0)))

        assertEquals(LayoutBook(default = layouts(0)), readLayoutBook(prefs))
        assertEquals(emptyList<String>(), prefs.asMap().keys.map { it.name }.filter { it.startsWith("home_grid_w_") })
    }

    @Test
    fun `the migration gives the picture on the wall the layout everyone had, and keeps it as the default`() {
        val prefs = mutablePreferencesOf()
        prefs.writeHomeLayouts(layouts(2))
        prefs.putSettings(Settings(wallpaper = WallpaperSettings(entries = listOf(WallpaperEntry("abc")), homeEntryId = "abc")))

        prefs.migrateToLayoutsPerWallpaper()

        val book = readLayoutBook(prefs)
        assertEquals(layouts(2), book.default)
        assertEquals(mapOf("abc" to layouts(2)), book.byWallpaper)
    }

    @Test
    fun `without a picture of ours on the wall the migration only keeps the default`() {
        val prefs = mutablePreferencesOf()
        prefs.writeHomeLayouts(layouts(2))

        prefs.migrateToLayoutsPerWallpaper()

        assertEquals(LayoutBook(default = layouts(2)), readLayoutBook(prefs))
    }
}
