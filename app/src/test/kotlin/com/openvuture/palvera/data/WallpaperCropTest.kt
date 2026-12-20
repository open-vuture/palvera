package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Crop arithmetic cannot be judged by eye: eight pixels off looks right. */
class WallpaperCropTest {

    /** A tall phone, and two pictures that disagree with it in opposite directions. */
    private val screenWidth = 1080
    private val screenHeight = 2400

    private fun window(
        sourceWidth: Int,
        sourceHeight: Int,
        entry: WallpaperEntry,
    ) = cropWindow(sourceWidth, sourceHeight, screenWidth, screenHeight, entry)

    private fun entry(fit: WallpaperFit, zoom: Float = 1f, offsetX: Float = 0f, offsetY: Float = 0f) =
        WallpaperEntry("x", fit, zoom, offsetX, offsetY)

    @Test
    fun `fill covers the whole screen and crops the picture instead`() {
        // A landscape photograph on a tall screen: the sides go, the height is used whole.
        val result = window(4000, 3000, entry(WallpaperFit.Fill))

        assertEquals(PixelRect.ofSize(screenWidth, screenHeight), result.destination)
        assertEquals(3000, result.source.height)
        assertTrue("cropped width ${result.source.width}", result.source.width < 4000)
    }

    @Test
    fun `fill crops the other way round for a picture taller than the screen`() {
        val result = window(1000, 4000, entry(WallpaperFit.Fill))

        assertEquals(PixelRect.ofSize(screenWidth, screenHeight), result.destination)
        assertEquals(1000, result.source.width)
        assertTrue("cropped height ${result.source.height}", result.source.height < 4000)
    }

    @Test
    fun `fit uses the whole picture and leaves a band`() {
        val result = window(4000, 3000, entry(WallpaperFit.Fit))

        assertEquals(PixelRect.ofSize(4000, 3000), result.source)
        assertEquals(screenWidth, result.destination.width)
        assertTrue(
            "destination height ${result.destination.height}",
            result.destination.height < screenHeight,
        )
        assertTrue(result.hasLetterbox(PixelRect.ofSize(screenWidth, screenHeight)))
    }

    @Test
    fun `fill leaves no band to fill`() {
        val result = window(4000, 3000, entry(WallpaperFit.Fill))

        assertTrue(!result.hasLetterbox(PixelRect.ofSize(screenWidth, screenHeight)))
    }

    @Test
    fun `stretch uses every pixel of both and distorts`() {
        val result = window(4000, 3000, entry(WallpaperFit.Stretch))

        assertEquals(PixelRect.ofSize(4000, 3000), result.source)
        assertEquals(PixelRect.ofSize(screenWidth, screenHeight), result.destination)
    }

    @Test
    fun `zooming a fitted picture turns the band into a crop`() {
        // The crossover is why zoom is one control: a zoomed Fit just runs out of spare screen.
        val gentle = window(4000, 3000, entry(WallpaperFit.Fit, zoom = 1.1f))
        val hard = window(4000, 3000, entry(WallpaperFit.Fit, zoom = 3f))

        assertTrue(gentle.hasLetterbox(PixelRect.ofSize(screenWidth, screenHeight)))
        assertTrue(!hard.hasLetterbox(PixelRect.ofSize(screenWidth, screenHeight)))
        assertTrue("zoomed source ${hard.source.width}", hard.source.width < 4000)
    }

    @Test
    fun `no offset centres the crop`() {
        val result = window(4000, 3000, entry(WallpaperFit.Fill))
        val cutAway = 4000 - result.source.width

        assertTrue("left ${result.source.left}", kotlin.math.abs(result.source.left - cutAway / 2) <= 1)
    }

    @Test
    fun `the offset slides the window across the picture, and clamps at both ends`() {
        val left = window(4000, 3000, entry(WallpaperFit.Fill, offsetX = -1f))
        val right = window(4000, 3000, entry(WallpaperFit.Fill, offsetX = 1f))

        assertEquals(0, left.source.left)
        assertEquals(4000, right.source.right)
    }

    @Test
    fun `the offset slides the picture across the screen when there is spare screen`() {
        val top = window(4000, 3000, entry(WallpaperFit.Fit, offsetY = -1f))
        val bottom = window(4000, 3000, entry(WallpaperFit.Fit, offsetY = 1f))

        assertEquals(0, top.destination.top)
        assertEquals(screenHeight, bottom.destination.bottom)
    }

    @Test
    fun `a picture the same shape as the screen is untouched by every fit`() {
        val whole = PixelRect.ofSize(screenWidth, screenHeight)

        for (fit in WallpaperFit.entries) {
            val result = window(screenWidth, screenHeight, entry(fit))

            assertEquals(fit.name, whole, result.source)
            assertEquals(fit.name, whole, result.destination)
        }
    }

    @Test
    fun `no rectangle is ever empty or inverted`() {
        val awkward = listOf(1 to 4000, 4000 to 1, 3 to 5, 5000 to 5000)

        for ((width, height) in awkward) {
            for (fit in WallpaperFit.entries) {
                for (zoom in listOf(1f, 1.7f, 3f)) {
                    for (offset in listOf(-1f, 0f, 1f)) {
                        val result = window(width, height, entry(fit, zoom, offset, offset))
                        val label = "$width x $height, $fit, zoom $zoom, offset $offset"

                        assertTrue("$label source width", result.source.width > 0)
                        assertTrue("$label source height", result.source.height > 0)
                        assertTrue("$label destination width", result.destination.width > 0)
                        assertTrue("$label destination height", result.destination.height > 0)
                        assertTrue("$label source left", result.source.left >= 0)
                        assertTrue("$label source right", result.source.right <= width)
                        assertTrue("$label source bottom", result.source.bottom <= height)
                    }
                }
            }
        }
    }

    @Test
    fun `an empty picture is a programming error, not a wallpaper`() {
        val attempt = runCatching { window(0, 100, entry(WallpaperFit.Fill)) }

        assertTrue(attempt.exceptionOrNull() is IllegalArgumentException)
    }

    /** Decoded at [neededSourceEdge], the crop still has at least one source pixel per screen pixel. */
    private fun assertSharpAfterDecode(sourceWidth: Int, sourceHeight: Int, entry: WallpaperEntry) {
        val edge = neededSourceEdge(sourceWidth, sourceHeight, screenWidth, screenHeight, entry)
        val shrink = edge.toFloat() / maxOf(sourceWidth, sourceHeight)
        val decodedWidth = (sourceWidth * shrink).toInt()
        val decodedHeight = (sourceHeight * shrink).toInt()
        val result = window(decodedWidth, decodedHeight, entry)

        assertTrue("edge $edge above the picture", edge <= maxOf(sourceWidth, sourceHeight))
        if (shrink < 1f) {
            assertTrue("width ${result.source.width} < ${result.destination.width}", result.source.width >= result.destination.width - 1)
            assertTrue("height ${result.source.height} < ${result.destination.height}", result.source.height >= result.destination.height - 1)
        }
    }

    @Test
    fun `needed edge keeps every fit and zoom sharp`() {
        val pictures = listOf(4000 to 3000, 3000 to 4000, 1000 to 4000, 8000 to 2000, 6000 to 6000)
        for ((width, height) in pictures) {
            for (fit in WallpaperFit.entries) {
                for (zoom in listOf(1f, 1.5f, 2.5f)) assertSharpAfterDecode(width, height, entry(fit, zoom))
            }
        }
    }

    @Test
    fun `needed edge stays below the old twice-the-screen read for a plain fill`() {
        // 48 MP photo on the reference phone: the old rule decoded 4800 px, a fill at zoom 1 needs 3200, 4000 with margin.
        val edge = neededSourceEdge(8000, 6000, screenWidth, screenHeight, entry(WallpaperFit.Fill))

        assertEquals(4001, edge)
    }

    @Test
    fun `needed edge never asks for more than the picture has`() {
        assertEquals(500, neededSourceEdge(500, 400, screenWidth, screenHeight, entry(WallpaperFit.Fill, zoom = 3f)))
    }
}
