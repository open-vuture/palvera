package com.openvuture.palvera.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrimmedGlyphTest {
    private fun canvas(width: Int, height: Int, vararg opaque: Pair<Int, Int>, alpha: Int = 0xFF): IntArray {
        val pixels = IntArray(width * height)
        for ((x, y) in opaque) pixels[y * width + x] = (alpha shl 24) or 0xFFFFFF
        return pixels
    }

    @Test
    fun boundsHugTheDrawnPixels() {
        val pixels = canvas(10, 8, 2 to 3, 6 to 5)
        assertEquals(GlyphBounds(2, 3, 7, 6), opaqueBounds(pixels, 10, 8))
    }

    @Test
    fun emptyGlyphHasNoBounds() {
        assertNull(opaqueBounds(IntArray(16), 4, 4))
    }

    @Test
    fun faintFringeIsIgnored() {
        assertNull(opaqueBounds(canvas(4, 4, 1 to 1, alpha = 0x10), 4, 4))
    }
}
