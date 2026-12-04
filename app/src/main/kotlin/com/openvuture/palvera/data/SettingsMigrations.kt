package com.openvuture.palvera.data

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.openvuture.palvera.launcher.palicons.PaliconsPack

/** One-time repairs of wrong old defaults; each changes one key from one old value, once. */
internal const val SETTINGS_SCHEMA_VERSION = 5

private val SCHEMA_VERSION = intPreferencesKey("schema_version")

internal fun schemaVersionOf(stored: Preferences): Int = stored[SCHEMA_VERSION] ?: 0

internal fun migrateSettings(stored: Preferences): Preferences {
    val migrated = stored.toMutablePreferences()

    if (schemaVersionOf(stored) < ACCENT_DEFAULT_FIX) {
        // A stored Off for the clock accent is the old default, not a choice.
        if (migrated[CLOCK_ACCENT] == ClockAccent.None.name) {
            migrated[CLOCK_ACCENT] = ClockAccent.Time.name
        }
    }

    if (schemaVersionOf(stored) < ICON_SHAPE_DROPPED) {
        // Every icon is a 4dp square; the old shape choice has nothing to steer.
        migrated.remove(ICON_SHAPE)
    }

    if (schemaVersionOf(stored) < FONT_LIBRARY) {
        // The single own font moves into the library and keeps drawing headings and text.
        if (!migrated[LEGACY_FONT_NAME].isNullOrEmpty()) {
            val adopted = FontChoice.Uploaded(LEGACY_FONT_ID).encode()
            if (migrated[HEADING_FONT] == null) migrated[HEADING_FONT] = adopted
            if (migrated[BODY_FONT] == null) migrated[BODY_FONT] = adopted
        }
        migrated.remove(LEGACY_FONT_NAME)
        migrated.remove(LEGACY_FONT_VERSION)
    }

    if (schemaVersionOf(stored) < PALICONS_DEFAULT) {
        // An empty icon pack from before Palicons is the old default, not a choice.
        if (migrated[ICON_PACK].isNullOrEmpty()) migrated[ICON_PACK] = PaliconsPack.PACKAGE
    }

    if (schemaVersionOf(stored) < STRIP_AND_BAR_DEFAULTS) {
        // A stored off from before is the old default, not a choice.
        if (migrated[ALPHABET_ENABLED] == false) migrated[ALPHABET_ENABLED] = true
        if (migrated[HIDE_STATUS_BAR] == false) migrated[HIDE_STATUS_BAR] = true
    }

    migrated[SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
    return migrated
}

/** DataStore's own hook, so the repair happens before the first read rather than after it. */
internal fun settingsMigration(): DataMigration<Preferences> = object : DataMigration<Preferences> {

    override suspend fun shouldMigrate(currentData: Preferences) =
        schemaVersionOf(currentData) < SETTINGS_SCHEMA_VERSION

    override suspend fun migrate(currentData: Preferences) = migrateSettings(currentData)

    override suspend fun cleanUp() = Unit
}

private const val ACCENT_DEFAULT_FIX = 1
private const val ICON_SHAPE_DROPPED = 2
private const val FONT_LIBRARY = 3
private const val PALICONS_DEFAULT = 4
private const val STRIP_AND_BAR_DEFAULTS = 5
