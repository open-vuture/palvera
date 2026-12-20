package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RandomWallpaperTest {

    private fun still(id: String, orientation: WallpaperOrientation = WallpaperOrientation.Portrait) =
        WallpaperEntry(id = id, orientation = orientation, kind = WallpaperKind.Static)

    private fun video(id: String) = WallpaperEntry(id = id, orientation = WallpaperOrientation.Portrait, kind = WallpaperKind.Live)

    private val library = WallpaperSettings(
        entries = listOf(still("s1"), still("s2"), still("s3"), video("v1"), video("v2"), still("l1", WallpaperOrientation.Landscape)),
    )

    @Test
    fun a_still_on_screen_gives_another_still_of_its_orientation() {
        val settings = library.copy(currentId = "s1")
        repeat(50) { seed ->
            val pick = settings.randomOfSameKind(WallpaperOrientation.Portrait, Random(seed))!!
            assertTrue(pick.id in setOf("s2", "s3"))
        }
    }

    @Test
    fun a_video_on_screen_gives_another_video() {
        val settings = library.copy(currentId = "v1")
        assertEquals("v2", settings.randomOfSameKind(WallpaperOrientation.Portrait, Random(1))?.id)
    }

    @Test
    fun never_the_picture_already_up() {
        val settings = library.copy(currentId = "s2")
        repeat(50) { seed -> assertNotEquals("s2", settings.randomOfSameKind(WallpaperOrientation.Portrait, Random(seed))?.id) }
    }

    @Test
    fun without_a_choice_a_still_is_picked() {
        val pick = library.randomOfSameKind(WallpaperOrientation.Portrait, Random(3))!!
        assertTrue(pick.id in setOf("s1", "s2", "s3"))
    }

    @Test
    fun the_home_screens_picture_counts_over_the_choice() {
        val settings = library.copy(currentId = "s1", homeEntryId = "s2")
        repeat(50) { seed -> assertEquals("s3", settings.randomOfSameKind(WallpaperOrientation.Portrait, Random(seed))?.id) }
    }

    @Test
    fun nothing_when_the_kind_has_no_other_picture() {
        assertNull(library.copy(landscapeId = "l1").randomOfSameKind(WallpaperOrientation.Landscape))
        assertNull(WallpaperSettings(entries = listOf(still("s1"))).copy(currentId = "s1").randomOfSameKind(WallpaperOrientation.Portrait))
    }
}
