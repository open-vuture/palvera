package com.openvuture.palvera.ui.theme

import com.openvuture.palvera.launcher.MainColour
import com.openvuture.palvera.launcher.WallpaperTones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WallpaperPaletteTest {

    /** A night sea, a sunset, a forest, a pale beach. */
    private val wallpapers = listOf(
        WallpaperTones(0xFF1A2A8C.toInt(), 0xFF0B1240.toInt(), 0xFF6FD3F0.toInt()),
        WallpaperTones(0xFFE8743B.toInt(), 0xFF5A2140.toInt(), null),
        WallpaperTones(0xFF2F5D34.toInt(), null, null),
        WallpaperTones(0xFFF2E6CF.toInt(), 0xFFB9D7E8.toInt(), null),
    )

    @Test
    fun `every wallpaper palette passes the guard in both themes`() {
        for (tones in wallpapers) {
            for (dark in listOf(true, false)) {
                val palette = wallpaperPalette(tones, dark)!!
                assertEquals("$tones dark=$dark", emptyList<ContrastViolation>(), validatePalette(palette))
            }
        }
    }

    @Test
    fun `a cool wallpaper gives a tinted grey of its own hue`() {
        val palette = wallpaperPalette(wallpapers[0], darkTheme = true)!!
        val surface = argbToHsl(palette.surface)
        assertTrue("surface $surface", surface.hue in 220f..250f)
        assertTrue("surface $surface", surface.saturation in 0.12f..0.23f)
    }

    @Test
    fun `a gold and blue portrait gets blue surfaces, not brown ones`() {
        // The emulator's Vermeer, as the platform reports it, most common first.
        val all = listOf(0xFFB78E51, 0xFF332E22, 0xFF517A9A, 0xFF6B513B, 0xFF96523F, 0xFFF9F7EA).map { it.toInt() }
        val palette = wallpaperPalette(WallpaperTones(all[0], all[1], all[2], all = all), darkTheme = true)!!
        assertTrue(argbToHsl(palette.surface).hue in 195f..215f)
    }

    @Test
    fun `a picture that is all warm gets a warm charcoal, never a brown card`() {
        val all = listOf(0xFF584125, 0xFF2C271E, 0xFF744B2C, 0xFF3C3B31).map { it.toInt() }
        val surface = argbToHsl(wallpaperPalette(WallpaperTones(all[0], all = all), darkTheme = true)!!.surface)
        assertTrue("surface $surface", surface.saturation <= 0.08f)
    }

    @Test
    fun `a measured main colour wins over the platform's list`() {
        val tones = wallpapers[1].copy(measuredMain = MainColour(hue = 200f, saturation = 0.5f))
        assertTrue(abs(argbToHsl(wallpaperPalette(tones, darkTheme = true)!!.surface).hue - 200f) < HUE_TOLERANCE)
    }

    @Test
    fun `no colour, or only grey, leaves the choice to the fallback`() {
        assertNull(wallpaperPalette(WallpaperTones(), darkTheme = true))
        assertNull(wallpaperPalette(WallpaperTones(0xFF7A7A7A.toInt(), 0xFF101010.toInt(), null), darkTheme = true))
    }

    private companion object {
        const val HUE_TOLERANCE = 6f
    }
}
