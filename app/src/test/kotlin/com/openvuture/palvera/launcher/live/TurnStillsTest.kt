package com.openvuture.palvera.launcher.live

import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperKind
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TurnStillsTest {
    private val video = WallpaperEntry("loop", kind = WallpaperKind.Live)
    private val wide = WallpaperEntry("wide", orientation = WallpaperOrientation.Landscape)

    @Test
    fun videoTurnsAsItsStill() {
        val settings = WallpaperSettings(entries = listOf(video)).withCurrent(video)
        assertEquals(video to video, turnStills(settings))
    }

    @Test
    fun videoAndPictureTurnIntoEachOther() {
        val settings = WallpaperSettings(entries = listOf(video, wide)).withCurrent(video).withCurrent(wide)
        assertEquals(video to wide, turnStills(settings))
    }

    @Test
    fun nothingChosenNothingToTurn() {
        assertNull(turnStills(WallpaperSettings()))
    }
}
