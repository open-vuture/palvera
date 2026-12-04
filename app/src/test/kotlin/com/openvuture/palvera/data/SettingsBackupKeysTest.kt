package com.openvuture.palvera.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupKeysTest {

    private val phoneOnly = listOf("wallpaper_home_id", "wallpaper_home_entry", "wallpaper_last_changed", "timer_ends_at")
    private val library = listOf("wallpaper_entries", "wallpaper_current", "wallpaper_landscape")

    @Test
    fun `what this phone's wallpaper manager reported and a running timer are never exported`() {
        assertTrue(SettingsBackup.NEVER_EXPORTED.containsAll(phoneOnly))
        library.forEach { assertFalse(it in SettingsBackup.NEVER_EXPORTED) }
    }

    @Test
    fun `a version 2 import replaces the wallpaper library`() {
        val kept = SettingsBackup.keptOnImport(2)
        assertTrue(kept.containsAll(phoneOnly))
        library.forEach { assertFalse(it in kept) }
    }

    @Test
    fun `a version 1 import keeps this phone's wallpaper library`() {
        assertTrue(SettingsBackup.keptOnImport(1).containsAll(phoneOnly + library))
    }

    @Test
    fun `a reset keeps the library and the migration marks`() {
        assertTrue(SettingsBackup.KEPT_ON_RESET.containsAll(phoneOnly + library + "schema_version"))
    }
}
