package com.openvuture.palvera.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.openvuture.palvera.launcher.home.GridItem
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.HomeLayouts
import com.openvuture.palvera.launcher.home.ScreenForm
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuSettingsTest {

    @Test
    fun `pinning twice keeps one entry, unpinning removes it`() {
        val pinned = Favourites.pin(Favourites.pin(listOf("a"), "b"), "b")
        assertEquals(listOf("a", "b"), pinned)
        assertEquals(listOf("a"), Favourites.unpin(pinned, "b"))
    }

    @Test
    fun `favourites survive encoding and lose blank or repeated lines`() {
        assertEquals(listOf("a/b@0", "c/d@10"), Favourites.decode(Favourites.encode(listOf("a/b@0", "c/d@10"))))
        assertEquals(listOf("x"), Favourites.decode("x\n\n x \n"))
    }

    @Test
    fun `entries keep their order and switches, unknown names drop, missing ones come back`() {
        val stored = "EditHome:0,Nonsense:1,Settings:1"
        val entries = MenuEntries.decode(stored)
        assertEquals(
            listOf(MenuFunction.EditHome, MenuFunction.Settings, MenuFunction.Wallpaper, MenuFunction.AppsAndSearch),
            entries.map { it.function },
        )
        assertFalse(entries.first().enabled)
        assertEquals(entries, MenuEntries.decode(MenuEntries.encode(entries)))
    }

    @Test
    fun `menu and alphabet settings survive a round trip`() {
        val settings = Settings(
            menu = MenuSettings(
                glyph = MenuGlyph.App,
                glyphAppKey = "a/b@0",
                entries = Settings().menu.entries.reversed(),
                favourites = listOf("x/y@0", "z/w@0"),
                hideButton = true,
            ),
            alphabet = AlphabetSettings(enabled = true, alwaysVisible = true),
        )
        val back = mutablePreferencesOf().apply { putSettings(settings) }.toSettings()
        assertEquals(settings.menu, back.menu)
        assertEquals(settings.alphabet, back.alphabet)
    }

    @Test
    fun `the own SVG glyph survives a round trip`() {
        val settings = Settings(menu = MenuSettings(glyph = MenuGlyph.Svg))
        val back = mutablePreferencesOf().apply { putSettings(settings) }.toSettings()
        assertEquals(MenuGlyph.Svg, back.menu.glyph)
    }

    @Test
    fun `the old alphabet switch carries over only where it hid the button`() {
        val hidden = mutablePreferencesOf().apply {
            this[androidx.datastore.preferences.core.booleanPreferencesKey("alphabet_enabled")] = true
            this[androidx.datastore.preferences.core.booleanPreferencesKey("alphabet_hides_menu_button")] = true
        }
        assertEquals(true, hidden.toSettings().menu.hideButton)

        val stripOff = mutablePreferencesOf().apply {
            this[androidx.datastore.preferences.core.booleanPreferencesKey("alphabet_hides_menu_button")] = true
        }
        assertEquals(false, stripOff.toSettings().menu.hideButton)
    }

    @Test
    fun `home icons move into the menu once, in reading order, and leave the widgets`() = runBlocking {
        val clock = HomeItem.Widget(WidgetKind.Native(NativeWidget.Clock), width = 16, height = 8)
        val prefs = mutablePreferencesOf()
        prefs.writeHomeLayouts(
            HomeLayouts(
                mapOf(
                    ScreenForm.NarrowPortrait to HomeGrid(
                        20,
                        24,
                        listOf(GridItem(clock, 0, 0), GridItem(HomeItem.Icon("b"), 12, 12), GridItem(HomeItem.Icon("a"), 4, 8)),
                    ),
                    ScreenForm.WideLandscape to HomeGrid(32, 20, listOf(GridItem(HomeItem.Icon("c"), 0, 0), GridItem(HomeItem.Icon("a"), 1, 0))),
                ),
            ),
        )
        val migration = homeIconsToFavouritesMigration()

        assertTrue(migration.shouldMigrate(prefs))
        val migrated = migration.migrate(prefs)

        assertEquals(listOf("a", "b", "c"), migrated.toSettings().menu.favourites)
        val narrow = readHomeLayouts(migrated).grids.getValue(ScreenForm.NarrowPortrait)
        assertEquals(listOf(GridItem(clock, 0, 0)), narrow.items)
        assertFalse(migration.shouldMigrate(migrated))
    }

    @Test
    fun `a glyph of the old fixed set comes back as its Lucide twin, the default dots as the new default`() {
        fun stored(glyph: String) = mutablePreferencesOf().apply {
            this[androidx.datastore.preferences.core.stringPreferencesKey("menu_glyph")] = glyph
        }.toSettings().menu

        assertEquals(MenuGlyph.Lucide to "menu", stored("Lines").let { it.glyph to it.glyphLucide })
        assertEquals(MenuGlyph.Lucide to DEFAULT_LUCIDE, stored("Dots").let { it.glyph to it.glyphLucide })
        assertEquals(MenuGlyph.Svg, stored("Svg").glyph)
        // A fresh install shows the blossom; the Lucide choice still starts on chevrons-up.
        assertEquals(MenuGlyph.Default to "chevrons-up", Settings().menu.let { it.glyph to it.glyphLucide })
    }
}
