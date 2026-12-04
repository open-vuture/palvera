package com.openvuture.palvera.launcher.depth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundEstimateTest {

    @Test
    fun `a red subject over blue keeps no blue at its soft edge`() {
        val width = 64
        val height = 8
        // Subject on the left, opacity falling 1 to 0 over cells 30 to 34, like a refined edge.
        val alpha = FloatArray(width * height) { i -> ((34 - i % width) / 4f).coerceIn(0f, 1f) }
        val image = FloatArray(alpha.size * 3)
        for (i in alpha.indices) {
            image[i * 3] = alpha[i] // red subject
            image[i * 3 + 2] = 1f - alpha[i] // blue background
        }
        val means = ForegroundEstimate.means(image, alpha, width, height)
        for (i in alpha.indices) {
            if (alpha[i] <= 0.02f || alpha[i] >= 1f) continue
            val red = ForegroundEstimate.foreground(image[i * 3], alpha[i], means.subject[i * 3], means.background[i * 3])
            val blue = ForegroundEstimate.foreground(image[i * 3 + 2], alpha[i], means.subject[i * 3 + 2], means.background[i * 3 + 2])
            assertTrue("cell ${i % width} at alpha ${alpha[i]}: red $red", red > 0.9f)
            assertTrue("cell ${i % width} at alpha ${alpha[i]}: blue $blue", blue < 0.1f)
        }
    }

    @Test
    fun `an opaque pixel keeps its own colour`() {
        assertEquals(0.3f, ForegroundEstimate.foreground(0.3f, 1f, 0.9f, 0.1f), 1e-6f)
    }
}
