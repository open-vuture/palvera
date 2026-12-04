package com.openvuture.palvera.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WallpaperPlacementTest {

    @Test
    fun `a picture of the window's own size lands exactly on it`() {
        assertEquals(WallpaperPlacement(IntOffset.Zero, IntSize(1008, 2244)), wallpaperPlacement(1008, 2244, 1008, 2244))
    }

    @Test
    fun `a larger picture covers the window and is centred`() {
        // The Pixel 8 Pro at its scaled resolution, with a picture fitted to the full one.
        val placement = wallpaperPlacement(1008, 2244, 1344, 2992)!!
        assertEquals(IntSize(1008, 2244), placement.size)
        assertEquals(IntOffset.Zero, placement.offset)
    }

    @Test
    fun `a wider picture overflows sideways by the same amount on both sides`() {
        val placement = wallpaperPlacement(1000, 2000, 2000, 2000)!!
        assertEquals(IntSize(2000, 2000), placement.size)
        assertEquals(IntOffset(-500, 0), placement.offset)
    }

    @Test
    fun `nothing is placed before the window has a size`() {
        assertNull(wallpaperPlacement(0, 0, 100, 100))
    }
}
