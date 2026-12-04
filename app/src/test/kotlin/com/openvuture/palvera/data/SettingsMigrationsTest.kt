package com.openvuture.palvera.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.openvuture.palvera.launcher.palicons.PaliconsPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A migration that runs twice takes a choice away: repair once, never touch again. */
class SettingsMigrationsTest {

    @Test
    fun `an accent left off by the old default is turned on`() {
        val stored = mutablePreferencesOf().apply { this[CLOCK_ACCENT] = ClockAccent.None.name }

        val migrated = migrateSettings(stored)

        assertEquals(ClockAccent.Time, migrated.toSettings().widgets.clock.accent)
    }

    @Test
    fun `an accent the user actually chose is left alone`() {
        val stored = mutablePreferencesOf().apply { this[CLOCK_ACCENT] = ClockAccent.Date.name }

        val migrated = migrateSettings(stored)

        assertEquals(ClockAccent.Date, migrated.toSettings().widgets.clock.accent)
    }

    @Test
    fun `turning the accent back off after the migration sticks`() {
        // Without the version stamp the repair runs every start and Off could not be kept.
        val repaired = migrateSettings(mutablePreferencesOf())
            .toMutablePreferences()
            .apply { this[CLOCK_ACCENT] = ClockAccent.None.name }

        assertFalse(schemaVersionOf(repaired) < SETTINGS_SCHEMA_VERSION)
        assertEquals(ClockAccent.None, migrateSettings(repaired).toSettings().widgets.clock.accent)
    }

    @Test
    fun `a fresh store is stamped and otherwise untouched`() {
        val migrated = migrateSettings(mutablePreferencesOf())

        assertEquals(Settings(), migrated.toSettings())
        assertEquals(SETTINGS_SCHEMA_VERSION, schemaVersionOf(migrated))
    }

    @Test
    fun `a store from before the stamp existed counts as version zero`() {
        assertTrue(schemaVersionOf(mutablePreferencesOf()) < SETTINGS_SCHEMA_VERSION)
    }

    @Test
    fun `an empty icon pack moves to Palicons once, a chosen pack stays`() {
        val stored = mutablePreferencesOf().apply { this[ICON_PACK] = "" }
        val migrated = migrateSettings(stored)
        assertEquals(PaliconsPack.PACKAGE, migrated.toSettings().appearance.iconPack)

        val chosen = mutablePreferencesOf().apply { this[ICON_PACK] = "com.example.pack" }
        assertEquals("com.example.pack", migrateSettings(chosen).toSettings().appearance.iconPack)

        val clearedAfterwards = migrated.toMutablePreferences().apply { this[ICON_PACK] = "" }
        assertEquals(null, migrateSettings(clearedAfterwards).toSettings().appearance.iconPack)
    }

    @Test
    fun `the alphabet strip and the hidden status bar turn on once`() {
        val stored = mutablePreferencesOf().apply {
            this[ALPHABET_ENABLED] = false
            this[HIDE_STATUS_BAR] = false
        }
        val migrated = migrateSettings(stored)
        assertTrue(migrated.toSettings().alphabet.enabled)
        assertTrue(migrated.toSettings().homeScreen.hideStatusBar)

        val offAgain = migrated.toMutablePreferences().apply { this[ALPHABET_ENABLED] = false }
        assertFalse(migrateSettings(offAgain).toSettings().alphabet.enabled)
    }

    @Test
    fun `the dropped icon shape leaves the store once`() {
        val stored = mutablePreferencesOf().apply {
            this[ICON_SHAPE] = "Circle"
            this[CLOCK_ACCENT] = ClockAccent.Date.name
        }
        val migrated = migrateSettings(stored)

        assertEquals(null, migrated[ICON_SHAPE])
        assertEquals(ClockAccent.Date, migrated.toSettings().widgets.clock.accent)
    }

    @Test
    fun `the single own font moves into the library for headings and text`() {
        val stored = mutablePreferencesOf().apply {
            this[SCHEMA_VERSION_FOR_TEST] = 2
            this[LEGACY_FONT_NAME] = "Inter"
            this[LEGACY_FONT_VERSION] = 42L
        }
        val migrated = migrateSettings(stored)

        val appearance = migrated.toSettings().appearance
        assertEquals(FontChoice.Uploaded(LEGACY_FONT_ID), appearance.headingFont)
        assertEquals(FontChoice.Uploaded(LEGACY_FONT_ID), appearance.bodyFont)
        assertEquals(null, migrated[LEGACY_FONT_NAME])
        assertEquals(null, migrated[LEGACY_FONT_VERSION])
    }

    @Test
    fun `without an own font a fresh install gets the default fonts`() {
        val appearance = migrateSettings(mutablePreferencesOf()).toSettings().appearance
        assertEquals(DefaultFonts.heading, appearance.headingFont)
        assertEquals(DefaultFonts.text, appearance.bodyFont)
    }
}

private val SCHEMA_VERSION_FOR_TEST = androidx.datastore.preferences.core.intPreferencesKey("schema_version")
