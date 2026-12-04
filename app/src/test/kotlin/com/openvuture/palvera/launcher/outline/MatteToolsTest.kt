package com.openvuture.palvera.launcher.outline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MatteToolsTest {

    @Test
    fun `value noise stays in 0 to 1 and is not flat`() {
        val noise = Noise.value(Random(3), 64, 32, 8f)
        assertTrue(noise.all { it in 0f..1f })
        assertTrue(noise.maxOrNull()!! - noise.minOrNull()!! > 0.2f)
    }

    @Test
    fun `blur keeps a constant and the sum of an impulse`() {
        assertTrue(Noise.blur(FloatArray(100) { 0.7f }, 10, 10, 2f).all { kotlin.math.abs(it - 0.7f) < 1e-5f })
        val impulse = FloatArray(41 * 41).also { it[20 * 41 + 20] = 1f }
        assertEquals(1f, Noise.blur(impulse, 41, 41, 2f).sum(), 1e-4f)
    }

    @Test
    fun `signed distance is negative inside, positive outside, near zero on a soft edge`() {
        val w = 40; val h = 1
        // A ramp from subject (left) to background (right) between x = 18 and x = 22.
        val matte = FloatArray(w) { x -> ((22 - x) / 4f).coerceIn(0f, 1f) }
        val sd = SignedDistance.of(matte, w, h)
        assertTrue(sd[5] < -5f)
        assertTrue(sd[35] > 5f)
        assertTrue(kotlin.math.abs(sd[20]) < 1f)
    }

    @Test
    fun `refinement moves a soft edge onto the picture's edge and leaves solid parts alone`() {
        val w = 40; val h = 20
        // The picture turns from white to black at x = 22; the matte's soft edge is centred on x = 20.
        val guide = FloatArray(w * h * 3) { i -> if ((i / 3) % w < 22) 1f else 0f }
        val matte = FloatArray(w * h) { i -> ((23 - i % w) / 6f).coerceIn(0f, 1f) }
        val fine = MatteRefine.refine(matte, guide, w, h)
        val row = 10 * w
        assertEquals(1f, fine[row + 2], 0f)
        assertEquals(0f, fine[row + 38], 0f)
        assertTrue("last white cell rises toward subject", fine[row + 21] > matte[row + 21])
        assertTrue("first black cell falls toward background", fine[row + 22] < matte[row + 22])
    }
}
