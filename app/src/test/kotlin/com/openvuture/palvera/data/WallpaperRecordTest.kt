package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperRecordTest {

    private val first = WallpaperEntry("first")
    private val second = WallpaperEntry("second")
    private val added = WallpaperEntry("added")

    @Test
    fun `recording a drawn picture keeps a picture added while it was being drawn`() {
        val stored = WallpaperSettings(entries = listOf(first, second, added), currentId = first.id)

        val after = stored.recordApplied(second, WallpaperTarget.Home, now = 10L, homeId = 7)

        assertEquals(listOf(first, second, added), after.entries)
        assertEquals(second.id, after.currentId)
        assertEquals(second.id, after.homeEntryId)
        assertEquals(7, after.homeWallpaperId)
    }

    @Test
    fun `a lock screen picture does not move the home screen's`() {
        val stored = WallpaperSettings(entries = listOf(first, second), currentId = first.id, homeEntryId = first.id, homeWallpaperId = 3)

        val after = stored.recordApplied(second, WallpaperTarget.Lock, now = 10L, homeId = 9)

        assertEquals(first.id, after.homeEntryId)
        assertEquals(3, after.homeWallpaperId)
        assertEquals(second.id, after.currentId)
    }

    @Test
    fun `a picture removed while it was being drawn is not brought back`() {
        val stored = WallpaperSettings(entries = listOf(first), currentId = first.id)

        assertEquals(stored, stored.recordApplied(second, WallpaperTarget.Home, now = 10L, homeId = 7))
    }
}
