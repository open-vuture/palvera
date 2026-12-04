package com.openvuture.palvera.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Widget accent shares the source colour with icons but is checked against the scrim. */
class WallpaperAccentTest {

    /** A photograph of a sunflower against a sky: the flower is not the dominant colour. */
    private val sky = 0xFF5A6E8C.toInt()
    private val flower = 0xFFA04908.toInt()
    private val leaf = 0xFF2F4A2B.toInt()

    @Test
    fun `the accent keeps the most colourful wallpaper colour's hue`() {
        val accent = wallpaperAccent(Palette.FallbackDark, WallpaperBrightness.Mixed, sky, flower, leaf)

        assertEquals(argbToHsl(flower).hue, argbToHsl(accent).hue, HUE_TOLERANCE)
    }

    @Test
    fun `a wallpaper the platform says nothing about gets a grey accent`() {
        val accent = wallpaperAccent(Palette.FallbackDark, WallpaperBrightness.Mixed)

        assertEquals(0f, argbToHsl(accent).saturation, 0.02f)
    }

    @Test
    fun `a grey wallpaper colour is skipped, because a grey has no hue to borrow`() {
        val grey = 0xFF6E6E6E.toInt()
        val accent = wallpaperAccent(Palette.FallbackDark, WallpaperBrightness.Mixed, grey, grey, grey)

        assertEquals(0f, argbToHsl(accent).saturation, 0.02f)
    }

    @Test
    fun `the accent clears the text ratio against the halo in every band`() {
        for (brightness in WallpaperBrightness.entries) {
            val background = scrimmedWallpaper(Palette.FallbackDark, brightness, sky)
            val accent = wallpaperAccent(Palette.FallbackDark, brightness, sky, flower, leaf)

            val ratio = contrastRatio(accent, background)
            assertTrue(
                "$brightness: ratio $ratio against ${background.toString(HEX)}",
                ratio >= ContrastRequirement.TEXT,
            )
        }
    }

    @Test
    fun `an accent taken from the wallpaper keeps the wallpaper's hue instead of bleaching`() {
        // Checking against the bare wallpaper forced a same-hue accent to white.
        val teal = 0xFF17708C.toInt()
        val accent = wallpaperAccent(Palette.FallbackDark, WallpaperBrightness.Mixed, teal, teal, teal)

        assertEquals(argbToHsl(teal).hue, argbToHsl(accent).hue, HUE_TOLERANCE)
        assertTrue(
            "saturation ${argbToHsl(accent).saturation}",
            argbToHsl(accent).saturation > 0.4f,
        )
    }

    @Test
    fun `even a white wallpaper is dark behind a glyph`() {
        // Without the halo the accent must survive the bare picture.
        val bright = scrimmedWallpaper(Palette.FallbackDark, WallpaperBrightness.Bright, 0xFFFFFFFF.toInt())

        assertTrue(
            "luminance ${relativeLuminance(bright)}",
            relativeLuminance(bright) < 0.2,
        )
    }

    @Test
    fun `the halo is what the accent is measured against, in every band`() {
        // The halo is dark at every brightness; only readability on it must hold.
        for (brightness in WallpaperBrightness.entries) {
            val background = scrimmedWallpaper(Palette.FallbackDark, brightness)
            val accent = wallpaperAccent(Palette.FallbackDark, brightness)

            assertTrue(
                "$brightness: ratio ${contrastRatio(accent, background)}",
                contrastRatio(accent, background) >= ContrastRequirement.TEXT,
            )
        }
    }

    @Test
    fun `a reported colour outranks the band, because the band was derived from it anyway`() {
        // Pins which band wins if wallpaperBrightnessOf and the flower ever disagree.
        val claimedBright =
            wallpaperAccent(Palette.FallbackDark, WallpaperBrightness.Bright, flower, sky, leaf)

        assertTrue(
            "lightness ${argbToHsl(claimedBright).lightness}",
            argbToHsl(claimedBright).lightness > 0.5f,
        )
    }

    private companion object {
        const val HUE_TOLERANCE = 1.0f
        const val HEX = 16
    }
}
