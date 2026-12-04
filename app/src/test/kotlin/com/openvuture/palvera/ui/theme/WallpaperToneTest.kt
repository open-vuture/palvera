package com.openvuture.palvera.ui.theme

import com.openvuture.palvera.data.WallpaperEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperToneTest {

    private fun solid(argb: Int) = IntArray(16) { argb }

    @Test
    fun `pictures run white, then red to violet, then dark`() {
        val white = toneOf(solid(0xFFF4F4F2.toInt()))
        val red = toneOf(solid(0xFFC0302A.toInt()))
        val green = toneOf(solid(0xFF2E8B3A.toInt()))
        val violet = toneOf(solid(0xFF7A3AC0.toInt()))
        val black = toneOf(solid(0xFF0E0E10.toInt()))

        val order = listOf(black, violet, white, green, red).sortedBy(::colourOrderOf)

        assertEquals(listOf(white, red, green, violet, black), order)
    }

    @Test
    fun `a grey sky does not drown a red roof`() {
        val pixels = IntArray(16) { if (it < 12) 0xFF8A8C90.toInt() else 0xFFD02020.toInt() }
        val hue = argbToHsl(toneOf(pixels)).hue

        assertTrue("hue $hue", hue < 20f || hue > 340f)
    }

    @Test
    fun `a tone is stored with its entry, and an old entry reads without one`() {
        val entry = WallpaperEntry("abc", tone = 0xFF336699.toInt())

        assertEquals(entry, WallpaperEntry.decodePositioned(entry.encode(3))?.second)
        assertEquals(null, WallpaperEntry.decodePositioned("0|abc@Fill,100,0,0,1,Portrait,Static")?.second?.tone)
    }
}
