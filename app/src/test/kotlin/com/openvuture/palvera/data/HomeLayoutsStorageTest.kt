package com.openvuture.palvera.data

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.HomeLayouts
import com.openvuture.palvera.launcher.home.ScreenForm
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutsStorageTest {

    private fun icon(key: String) = HomeItem.Icon(key)

    @Test
    fun `grids survive a write and a read`() {
        val layouts = HomeLayouts(
            mapOf(
                ScreenForm.NarrowPortrait to HomeGrid(20, 24, listOf(GridItem(icon("a"), 2, 3))),
                ScreenForm.WideLandscape to HomeGrid(32, 20, listOf(GridItem(icon("b"), 7, 4))),
            ),
        )
        val prefs = mutablePreferencesOf()

        prefs.writeHomeLayouts(layouts)

        assertEquals(layouts, readHomeLayouts(prefs))
    }

    @Test
    fun `the shared order becomes the narrow portrait grid, keys removed in the same edit`() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("home_layout_mode") to "Adapt",
            stringPreferencesKey("home_arrangement_shared") to "i|a\ng\ni|b",
        )

        assertTrue(prefs.migrateLegacyLayoutIn())

        // Home holds widgets only: the icons go to the corner menu, in the order they had.
        val layouts = readHomeLayouts(prefs)
        assertEquals(setOf(ScreenForm.NarrowPortrait), layouts.grids.keys)
        assertTrue(layouts.grids.getValue(ScreenForm.NarrowPortrait).items.isEmpty())
        assertEquals(listOf("a", "b"), prefs.toSettings().menu.favourites)
        assertNull(prefs[stringPreferencesKey("home_arrangement_shared")])
        assertNull(prefs[stringPreferencesKey("home_layout_mode")])
        assertFalse(prefs.migrateLegacyLayoutIn())
    }

    @Test
    fun `per-screen orders become one grid per shape`() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("home_layout_mode") to "PerForm",
            stringPreferencesKey("home_arrangement_shared") to "i|shared",
            stringPreferencesKey("home_arrangement_narrow_portrait") to "i|p",
            stringPreferencesKey("home_arrangement_wide_landscape") to "g\ni|w",
        )

        prefs.migrateLegacyLayoutIn()

        val layouts = readHomeLayouts(prefs)
        assertEquals(setOf(ScreenForm.NarrowPortrait, ScreenForm.WideLandscape), layouts.grids.keys)
        assertEquals(listOf("p", "w"), prefs.toSettings().menu.favourites)
        assertNull(prefs[stringPreferencesKey("home_arrangement_wide_landscape")])
    }

    @Test
    fun `the legacy wall is converted straight to a grid`() {
        val prefs = mutablePreferencesOf(
            stringSetPreferencesKey("rail_icons") to setOf("r@0,0"),
            stringPreferencesKey("home_preset") to "WidgetWall",
        )

        assertTrue(prefs.migrateLegacyLayoutIn())

        assertTrue(readHomeLayouts(prefs).grids.getValue(ScreenForm.NarrowPortrait).items.isEmpty())
        assertEquals(listOf("r"), prefs.toSettings().menu.favourites)
        assertNull(prefs[stringSetPreferencesKey("rail_icons")])
    }

    @Test
    fun `a stored grid is never overwritten by leftovers`() {
        val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 2, 1)
        val kept = HomeLayouts(mapOf(ScreenForm.NarrowPortrait to HomeGrid(20, 24, listOf(GridItem(clock, 1, 1)))))
        val prefs = mutablePreferencesOf(stringPreferencesKey("home_arrangement_shared") to "i|x")
        prefs.writeHomeLayouts(kept)

        prefs.migrateLegacyLayoutIn()

        assertEquals(kept, readHomeLayouts(prefs))
        assertNull(prefs[stringPreferencesKey("home_arrangement_shared")])
    }

    @Test
    fun `the store migration runs while any legacy key is left and converts the wall`() = runBlocking {
        val migration = homeLayoutMigration()
        val stored = mutablePreferencesOf(
            stringSetPreferencesKey("widgets") to setOf("native:Clock@0,2,0,0"),
            stringSetPreferencesKey("rail_icons") to setOf("r@0,0"),
            stringPreferencesKey("home_preset") to "WidgetWall",
        )

        assertTrue(migration.shouldMigrate(stored))
        val migrated = migration.migrate(stored)

        // 4 x 2 whole cells, stored in quarters.
        val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), 16, 8, showBackground = false, showBorder = false)
        assertEquals(listOf(GridItem(clock, 0, 0)), readHomeLayouts(migrated).grids.getValue(ScreenForm.NarrowPortrait).items)
        assertEquals(listOf("r"), migrated.toSettings().menu.favourites)
        assertFalse(migration.shouldMigrate(migrated))
    }

    @Test
    fun `any single legacy key is enough to clean up`() = runBlocking {
        val stored = mutablePreferencesOf(intPreferencesKey("column_override") to 6)

        assertTrue(homeLayoutMigration().shouldMigrate(stored))
        assertFalse(homeLayoutMigration().shouldMigrate(homeLayoutMigration().migrate(stored)))
    }

    @Test
    fun `a store with nothing old is left alone`() = runBlocking {
        assertFalse(homeLayoutMigration().shouldMigrate(mutablePreferencesOf()))
    }

    @Test
    fun `icons that only fitted on added rows leave those rows behind them, and none is lost`() {
        // 70 icons and a clock on 5 columns: 12 rows, 60 icons placed, the rest find no cell.
        val order = (listOf("w|4,2,0,0,100|native:Clock") + (0 until 70).map { "i|$it" }).joinToString("\n")
        val prefs = mutablePreferencesOf(stringPreferencesKey("home_arrangement_shared") to order)

        prefs.migrateLegacyLayoutIn()

        val grid = readHomeLayouts(prefs).grids.getValue(ScreenForm.NarrowPortrait)
        // The six rows those builds gave a phone, in quarters; the board scales them onto its raster.
        assertEquals(24, grid.rows)
        val menu = prefs.toSettings().menu
        assertEquals((0 until 70).map { "$it" }, menu.favourites)
    }
}
