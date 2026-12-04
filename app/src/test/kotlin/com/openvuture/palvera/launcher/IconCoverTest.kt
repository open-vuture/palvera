package com.openvuture.palvera.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Which artwork brings its own plate, and how far it is scaled so the outline lies on it. */
class IconCoverTest {

    private val size = PROBE_SIZE

    private fun alphaOf(solid: (x: Float, y: Float) -> Boolean): IntArray =
        IntArray(size * size) { index ->
            val x = index % size + 0.5f
            val y = index / size + 0.5f
            if (solid(x, y)) 255 else 0
        }

    private fun cover(alpha: IntArray, cornerFraction: Float): Float? =
        coverScale(alpha, size, cornerFraction)?.share

    private val circle = alphaOf { x, y ->
        val dx = x - size / 2f
        val dy = y - size / 2f
        dx * dx + dy * dy <= (size / 2f) * (size / 2f)
    }

    @Test
    fun `a circle under a round outline is drawn as it is`() {
        assertEquals(1f, cover(circle, 0.5f)!!, 0.051f)
    }

    @Test
    fun `a circle under a square outline grows until the square sits inside it`() {
        val scale = cover(circle, 0.02f)!!
        // The square inscribed in a circle needs sqrt(2); less leaves the corners empty.
        assertEquals(1.42f, scale, 0.051f)
    }

    @Test
    fun `a full square covers every outline at its own size`() {
        val square = alphaOf { _, _ -> true }
        assertEquals(1f, cover(square, 0.02f)!!, 0.001f)
        assertEquals(1f, cover(square, 0.5f)!!, 0.001f)
    }

    @Test
    fun `a small plate in a transparent canvas is still its own plate`() {
        val inset = alphaOf { x, y -> x in 12f..36f && y in 12f..36f }
        assertNotNull(cover(inset, 0.25f))
    }

    @Test
    fun `a soft shadow under a circle does not move or grow its plate`() {
        val shadowed = IntArray(size * size) { index ->
            val x = index % size + 0.5f
            val y = index / size + 0.5f
            val dx = x - size / 2f
            val inCircle = dx * dx + (y - 22f) * (y - 22f) <= 20f * 20f
            val inShadow = dx * dx + (y - 26f) * (y - 26f) <= 21f * 21f
            when {
                inCircle -> 255
                inShadow -> 80
                else -> 0
            }
        }
        assertEquals(1f, cover(shadowed, 0.5f)!!, 0.051f)
        assertEquals(1.42f, cover(shadowed, 0.02f)!!, 0.051f)
    }

    @Test
    fun `a corner larger than half the icon is read as round instead of failing`() {
        assertEquals(1f, cover(circle, 0.8f)!!, 0.051f)
    }

    @Test
    fun `line art has no plate and keeps ours`() {
        val cross = alphaOf { x, y -> kotlin.math.abs(x - size / 2f) < 3f || kotlin.math.abs(y - size / 2f) < 3f }
        assertNull(cover(cross, 0.25f))
    }

    @Test
    fun `a ring with a hole in it has no plate`() {
        val ring = alphaOf { x, y ->
            val dx = x - size / 2f
            val dy = y - size / 2f
            val distance = dx * dx + dy * dy
            distance <= 24f * 24f && distance >= 14f * 14f
        }
        assertNull(cover(ring, 0.5f))
    }
}
