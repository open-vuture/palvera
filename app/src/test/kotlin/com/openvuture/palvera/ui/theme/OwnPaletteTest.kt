package com.openvuture.palvera.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnPaletteTest {

    private val teal = 0xFF1F8A80.toInt()

    @Test
    fun `the own colour leads, its contrast is turned by the golden angle, its help colour is calmer`() {
        val tones = ownColourTones(teal)
        val main = argbToHsl(teal)

        assertEquals(teal, tones.primary)
        val contrast = argbToHsl(tones.secondary!!)
        assertEquals((main.hue + 137.5f) % 360f, contrast.hue, 1.5f)
        val help = argbToHsl(tones.tertiary!!)
        assertEquals(main.saturation * 0.6f, help.saturation, 0.03f)
    }

    @Test
    fun `surfaces built from the own colour carry its hue`() {
        val palette = wallpaperPalette(ownColourTones(teal), darkTheme = true)

        assertNotNull(palette)
        val surface = argbToHsl(palette!!.surface)
        assertEquals(argbToHsl(teal).hue, surface.hue, 3f)
        assertTrue("surface keeps a trace of colour", surface.saturation > 0.05f)
    }
}
