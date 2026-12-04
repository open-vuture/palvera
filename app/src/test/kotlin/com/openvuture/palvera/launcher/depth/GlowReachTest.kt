package com.openvuture.palvera.launcher.depth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlowReachTest {
    private val width = 120
    private val height = 200

    /** A dark picture with a subject block at the bottom left. */
    private fun scene(): Pair<FloatArray, BooleanArray> {
        val luminance = FloatArray(width * height) { 0.1f }
        val subject = BooleanArray(width * height) { i -> i % width in 10..40 && i / width in 120..180 }
        return luminance to subject
    }

    private fun FloatArray.paint(x: IntRange, y: IntRange, value: Float) {
        for (yy in y) for (xx in x) this[yy * width + xx] = value
    }

    @Test
    fun `smoke rising in pieces beside the subject joins it`() {
        val (luminance, subject) = scene()
        // A thin bright column a few pixels right of the subject, broken once on its way up.
        luminance.paint(48..50, 90..118, 0.95f)
        luminance.paint(49..51, 60..86, 0.95f)

        val alpha = GlowReach.alpha(luminance, width, height, subject)

        assertTrue(alpha[100 * width + 49] > 0.5f)
        assertTrue(alpha[70 * width + 50] > 0.5f)
    }

    @Test
    fun `the last small puff of a trail joins, the same puff beside the figure does not`() {
        val (luminance, subject) = scene()
        luminance.paint(48..50, 90..118, 0.95f) // the trail, large enough on its own
        luminance.paint(48..50, 85..87, 0.95f) // a puff just above it, too small to join off the subject
        luminance.paint(43..45, 160..162, 0.95f) // the same puff right beside the figure

        val alpha = GlowReach.alpha(luminance, width, height, subject)

        assertTrue(alpha[86 * width + 49] > 0.5f)
        assertEquals(0f, alpha[161 * width + 44], 0.01f)
    }

    @Test
    fun `a sparkle and a light far away stay behind`() {
        val (luminance, subject) = scene()
        luminance.paint(45..45, 150..150, 0.95f) // one bright pixel next to the subject
        luminance.paint(95..110, 10..25, 0.95f) // a moon in the far corner

        val alpha = GlowReach.alpha(luminance, width, height, subject)

        assertEquals(0f, alpha[150 * width + 45], 0.01f)
        assertEquals(0f, alpha[15 * width + 100], 0.01f)
    }

    @Test
    fun `a bright but flat area is no glow`() {
        val luminance = FloatArray(width * height) { 0.9f }
        val subject = BooleanArray(width * height) { i -> i % width in 10..40 && i / width in 120..180 }

        val alpha = GlowReach.alpha(luminance, width, height, subject)

        assertTrue(alpha.all { it < 0.01f })
    }
}
