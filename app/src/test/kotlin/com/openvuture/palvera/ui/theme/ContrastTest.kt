package com.openvuture.palvera.ui.theme

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val MID_GREY = 0xFF777777.toInt()

class ContrastTest {

    @Test
    fun `luminance spans zero to one`() {
        assertEquals(0.0, relativeLuminance(BLACK), 1e-9)
        assertEquals(1.0, relativeLuminance(WHITE), 1e-9)
    }

    @Test
    fun `luminance ignores the alpha channel`() {
        // Alpha is composition, not colour; reading it as a channel corrupts every ratio.
        val opaque = 0xFF3F5F8F.toInt()
        val transparent = 0x003F5F8F
        assertEquals(relativeLuminance(opaque), relativeLuminance(transparent), 1e-9)
    }

    @Test
    fun `black on white is the maximum ratio`() {
        assertEquals(21.0, contrastRatio(BLACK, WHITE), 0.01)
    }

    @Test
    fun `a colour against itself is the minimum ratio`() {
        assertEquals(1.0, contrastRatio(MID_GREY, MID_GREY), 1e-9)
    }

    @Test
    fun `ratio does not depend on argument order`() {
        assertEquals(
            contrastRatio(BLACK, WHITE),
            contrastRatio(WHITE, BLACK),
            1e-9,
        )
    }

    @Test
    fun `best foreground is white on dark and black on light`() {
        assertEquals(WHITE, bestForegroundOn(0xFF1A1C1F.toInt()))
        assertEquals(BLACK, bestForegroundOn(0xFFF4F5F8.toInt()))
    }

    @Test
    fun `ensureContrast leaves a pair that already passes untouched`() {
        val foreground = 0xFF1A1C1F.toInt()
        val background = 0xFFF4F5F8.toInt()
        assertEquals(foreground, ensureContrast(foreground, background, ContrastRequirement.TEXT))
    }

    @Test
    fun `ensureContrast lifts a failing pair over the threshold`() {
        // Mid grey on mid grey: no contrast at all, so the guard has to move it.
        val fixed = ensureContrast(MID_GREY, MID_GREY, ContrastRequirement.TEXT)
        assertTrue(
            "expected at least ${ContrastRequirement.TEXT}, got ${contrastRatio(fixed, MID_GREY)}",
            contrastRatio(fixed, MID_GREY) >= ContrastRequirement.TEXT,
        )
    }

    @Test
    fun `ensureContrast keeps the hue it was given`() {
        // Shifting lightness keeps the accent recognisably the user's.
        val orange = 0xFFD98A3A.toInt()
        val background = 0xFFE0E0E0.toInt()
        val fixed = ensureContrast(orange, background, ContrastRequirement.TEXT)

        assertEquals(argbToHsl(orange).hue.toDouble(), argbToHsl(fixed).hue.toDouble(), 2.0)
        assertTrue(contrastRatio(fixed, background) >= ContrastRequirement.TEXT)
    }

    @Test
    fun `ensureContrast still returns a legible colour when neither direction reaches the target`() {
        // 21:1 is impossible on mid grey; the guard must not return the unreadable original.
        val fixed = ensureContrast(MID_GREY, MID_GREY, 21.0)
        assertTrue(fixed == BLACK || fixed == WHITE)
    }

    @Test
    fun `hsl conversion round trips within a rounding step`() {
        for (color in listOf(0xFF3F5F8F, 0xFFBA1A1A, 0xFFF4F5F8, 0xFF1A1C1F, 0xFF00FF00, 0xFF777777)) {
            val argb = color.toInt()
            val roundTripped = hslToArgb(argbToHsl(argb))
            for (shift in listOf(16, 8, 0)) {
                assertEquals(
                    "channel at shift $shift of ${Integer.toHexString(argb)}",
                    ((argb shr shift) and 0xFF).toDouble(),
                    ((roundTripped shr shift) and 0xFF).toDouble(),
                    1.0,
                )
            }
        }
    }

    @Test
    fun `greyscale survives the round trip`() {
        // Saturation is zero here, which is the division-by-zero case in the hue formula.
        val grey = 0xFF808080.toInt()
        assertEquals(0f, argbToHsl(grey).saturation, 1e-6f)
        assertEquals(grey, hslToArgb(argbToHsl(grey)))
    }

    @Test
    fun `ink holds the text ratio on every plate it is drawn on`() {
        val plates = listOf(0xFF1A1C1F.toInt(), 0xFF2B2E33.toInt(), 0xFF3A2E2B.toInt())
        val ink = readableOnAll(0xFF555555.toInt(), plates).toArgb()

        plates.forEach { assertTrue(contrastRatio(ink, it) >= ContrastRequirement.TEXT) }
    }
}
