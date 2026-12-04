package com.openvuture.palvera.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins shipped palettes to the ratios in docs/style-guide.md so the two cannot drift. */
class PaletteContrastTest {

    @Test
    fun `light fallback palette passes the guard`() {
        assertEquals(emptyList<ContrastViolation>(), validatePalette(Palette.FallbackLight))
    }

    @Test
    fun `dark fallback palette passes the guard`() {
        assertEquals(emptyList<ContrastViolation>(), validatePalette(Palette.FallbackDark))
    }

    @Test
    fun `light fallback ratios match the style guide`() {
        val p = Palette.FallbackLight
        assertRatio(15.66, p.onSurface, p.surface, "onSurface on surface")
        assertRatio(10.29, p.accent, p.surface, "accent on surface")
        assertRatio(5.78, p.accentMuted, p.surface, "accentMuted on surface")
        assertRatio(4.11, p.outline, p.surface, "outline on surface")
        assertRatio(5.93, p.error, p.surface, "error on surface")
        assertRatio(11.21, p.onAccent, p.accent, "derived onAccent")
        assertRatio(6.46, p.onError, p.error, "derived onError")
    }

    @Test
    fun `dark fallback ratios match the style guide`() {
        val p = Palette.FallbackDark
        assertRatio(13.54, p.onSurface, p.surface, "onSurface on surface")
        assertRatio(11.63, p.accent, p.surface, "accent on surface")
        assertRatio(8.41, p.accentMuted, p.surface, "accentMuted on surface")
        assertRatio(5.42, p.outline, p.surface, "outline on surface")
        assertRatio(10.06, p.error, p.surface, "error on surface")
        assertRatio(14.3, p.onAccent, p.accent, "derived onAccent")
        assertRatio(12.37, p.onError, p.error, "derived onError")
    }

    @Test
    fun `derived text colour flips with the palette`() {
        assertEquals(0xFFFFFFFF.toInt(), Palette.FallbackLight.onAccent)
        assertEquals(0xFF000000.toInt(), Palette.FallbackDark.onAccent)
    }

    @Test
    fun `a palette whose surface swallows its text is rejected, naming the pair`() {
        val unreadable = Palette.FallbackLight.copy(onSurface = 0xFFF0F1F4.toInt())
        val violations = validatePalette(unreadable)

        assertEquals(1, violations.size)
        assertEquals("onSurface", violations.single().foreground)
        assertEquals("surface", violations.single().background)
        assertEquals(ContrastRequirement.TEXT, violations.single().required, 1e-9)
        assertTrue(violations.single().actual < ContrastRequirement.TEXT)
    }

    @Test
    fun `every violated pair is reported, not just the first`() {
        val bad = Palette.FallbackLight.copy(
            onSurface = 0xFFF0F1F4.toInt(),
            outline = 0xFFF2F3F6.toInt(),
        )
        assertEquals(
            listOf("onSurface", "outline"),
            validatePalette(bad).map { it.foreground },
        )
    }

    @Test
    fun `scrim gets darker as the wallpaper gets brighter`() {
        assertEquals(0.45f, scrimAlphaFor(WallpaperBrightness.Bright), 1e-6f)
        assertEquals(0.35f, scrimAlphaFor(WallpaperBrightness.Mixed), 1e-6f)
        assertEquals(0.25f, scrimAlphaFor(WallpaperBrightness.Dark), 1e-6f)
    }

    private fun assertRatio(expected: Double, foreground: Int, background: Int, what: String) {
        assertEquals(what, expected, contrastRatio(foreground, background), 0.01)
    }
}
