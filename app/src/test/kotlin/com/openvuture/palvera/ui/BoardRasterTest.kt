package com.openvuture.palvera.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BoardRasterTest {

    @Test
    fun `cells are whole pixels, as wide as they are high`() {
        // 2.625 is 420dpi, the phone emulator: 8dp is exactly 21px.
        val raster = BoardRaster.fitting(widthPx = 1000, heightPx = 2000, density = 2.625f)

        assertEquals(21, raster.cellPx)
        assertEquals(47 to 95, raster.columns to raster.rows)
    }

    @Test
    fun `the slack of less than one cell is split evenly round the edges`() {
        val raster = BoardRaster.fitting(widthPx = 1000, heightPx = 2000, density = 2.625f)

        // 47 x 21 = 987px of 1000, 95 x 21 = 1995px of 2000.
        assertEquals(6 to 2, raster.originXPx to raster.originYPx)
    }

    @Test
    fun `a tablet gets a raster of the same small cells`() {
        // 1232 x 704dp at 320dpi, a 1280 x 800dp tablet inside its insets.
        val raster = BoardRaster.fitting(widthPx = 2464, heightPx = 1408, density = 2f)

        assertEquals(16, raster.cellPx)
        assertEquals(154 to 88, raster.columns to raster.rows)
        assertEquals(8f, raster.cellDp(2f))
    }
}
