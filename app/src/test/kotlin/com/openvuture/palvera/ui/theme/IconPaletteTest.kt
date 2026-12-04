package com.openvuture.palvera.ui.theme

import com.openvuture.palvera.data.IconStyleChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A themed icon takes one of four flat looks, every colour from the wallpaper. */
class IconPaletteTest {

    /** A photograph of a sunflower against a sky: the flower is not the dominant colour. */
    private val sky = 0xFF5A6E8C.toInt()
    private val flower = 0xFFA04908.toInt()
    private val leaf = 0xFF2F4A2B.toInt()

    private val looks = IconStyleChoice.entries

    @Test
    fun `settings take the icons' accent, one hue everywhere`() {
        val icons = iconPalette(Palette.FallbackDark, sky, flower, leaf)
        val unified = Palette.FallbackDark.withAccentOf(icons)

        assertEquals(argbToHsl(icons.accent).hue, argbToHsl(unified.accent).hue, 1.0f)
        assertEquals(argbToHsl(icons.accent).hue, argbToHsl(unified.accentMuted).hue, 1.0f)
        assertTrue(contrastRatio(unified.accent, unified.surface) >= 4.5)
    }

    @Test
    fun `the most colourful wallpaper colour becomes the accent, not the first one`() {
        val icons = iconPalette(Palette.FallbackDark, sky, flower, leaf)

        assertEquals(argbToHsl(flower).hue, argbToHsl(icons.accent).hue, 1.0f)
        assertNotEquals(argbToHsl(sky).hue, argbToHsl(icons.accent).hue, 1.0f)
    }

    @Test
    fun `a near-black wallpaper colour still comes out as a full accent`() {
        // The flower arrives as a dark burnt orange; the plate is the orange the flower looks like.
        val accent = argbToHsl(iconPalette(Palette.FallbackDark, sky, flower, leaf).accent)

        assertTrue("lightness ${accent.lightness}", accent.lightness > 0.5f)
        assertTrue("saturation ${accent.saturation}", accent.saturation >= 0.7f)
    }

    @Test
    fun `no look has a pale or dark tint of the surface as its plate`() {
        // A plate mixed from the surface read as smoked glass.
        for (palette in listOf(Palette.FallbackDark, Palette.FallbackLight)) {
            val icons = iconPalette(palette, sky, flower, leaf)
            for (look in looks) {
                val plate = icons.themed(look).plate
                if (plate ushr 24 == 0) continue
                val hsl = argbToHsl(plate)
                // From 0.24: the light theme's deep plates (a yellow must go that dark for a light glyph).
                val isFullColour = hsl.saturation >= 0.6f && hsl.lightness in 0.24f..0.75f
                val isPureBlackOrWhite = plate == 0xFF000000.toInt() || plate == 0xFFFFFFFF.toInt()
                assertTrue("$look plate $hsl", isFullColour || isPureBlackOrWhite)
            }
        }
    }

    @Test
    fun `in the light theme solid is a deep plate under a light glyph`() {
        for (source in listOf(sky, flower, leaf, 0xFFE9D23A.toInt())) {
            val solid = iconPalette(Palette.FallbackLight, source).themed(IconStyleChoice.Solid)
            assertTrue(relativeLuminance(solid.symbol) > relativeLuminance(solid.plate))
            assertTrue(contrastRatio(solid.symbol, solid.plate) >= 3.0)
        }
    }

    @Test
    fun `a wallpaper with no hue gives grey icons, not an invented colour`() {
        // A grey or black-and-white picture: greys, the counterpart of the ground.
        val nearlyGrey = 0xFF6E7480.toInt()
        assertEquals(0f, argbToHsl(iconPalette(Palette.FallbackDark, nearlyGrey).accent).saturation, 0.02f)
    }

    @Test
    fun `soft wears the wallpaper colour more quietly than strong`() {
        val strong = argbToHsl(iconPalette(Palette.FallbackDark, sky, flower, leaf, saturationScale = 1f).accent)
        val soft = argbToHsl(iconPalette(Palette.FallbackDark, sky, flower, leaf, saturationScale = 0.38f).accent)
        assertEquals(strong.hue, soft.hue, 1f)
        assertTrue(soft.saturation < strong.saturation * 0.5f)
    }

    @Test
    fun `an own colour is the solid plate exactly`() {
        val picked = 0xFF3E9E8F.toInt()
        assertEquals(picked, ownIconPalette(Palette.FallbackDark, picked).themed(IconStyleChoice.Solid).plate)
    }

    @Test
    fun `greys and near-blacks are not mistaken for accents`() {
        assertNull(mostColourful(0xFF808080.toInt(), 0xFF050505.toInt(), 0xFFFEFEFE.toInt()))
        assertEquals(flower, mostColourful(0xFF808080.toInt(), flower))
    }

    @Test
    fun `every glyph clears the non-text ratio against what it stands on`() {
        val cases = listOf(
            Palette.FallbackDark to iconPalette(Palette.FallbackDark, sky, flower, leaf),
            Palette.FallbackLight to iconPalette(Palette.FallbackLight, sky, flower, leaf),
            Palette.FallbackDark to Palette.FallbackDark.iconPalette(),
            Palette.FallbackLight to Palette.FallbackLight.iconPalette(),
            Palette.FallbackDark to iconPalette(Palette.FallbackDark, flower),
        )
        for ((palette, icons) in cases) {
            for (look in looks) {
                val colors = icons.themed(look)
                // Bare has no plate: its glyph stands on the surface behind it.
                val ground = if (colors.plate ushr 24 == 0) palette.surface else colors.plate
                val ratio = contrastRatio(colors.symbol, ground)
                assertTrue("$look: $ratio", ratio >= ContrastRequirement.NON_TEXT)
            }
        }
    }

    @Test
    fun `a wallpaper that reports nothing falls back to the palette`() {
        assertEquals(Palette.FallbackDark.iconPalette(), iconPalette(Palette.FallbackDark))
    }

    @Test
    fun `every plate is opaque or absent, every glyph opaque`() {
        // Rasterised into a bitmap: a translucent plate leaves a see-through square.
        val icons = iconPalette(Palette.FallbackLight, sky, flower, leaf)
        for (look in looks) {
            val colors = icons.themed(look)
            assertTrue(colors.plate ushr 24 == 0xFF || colors.plate ushr 24 == 0)
            assertEquals(0xFF, colors.symbol ushr 24)
        }
        assertEquals(0xFF, icons.legacyPlate ushr 24)
    }
}
