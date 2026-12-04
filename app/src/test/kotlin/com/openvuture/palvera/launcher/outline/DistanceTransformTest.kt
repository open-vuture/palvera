package com.openvuture.palvera.launcher.outline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceTransformTest {

    @Test
    fun `one seed gives the plain euclidean distance and itself as nearest`() {
        val w = 9; val h = 7
        val seed = BooleanArray(w * h).also { it[3 * w + 4] = true }
        val result = DistanceTransform.of(seed, w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x - 4; val dy = y - 3
            assertEquals((dx * dx + dy * dy).toDouble(), result.squared[y * w + x], 1e-9)
            assertEquals(3 * w + 4, result.nearest[y * w + x])
        }
    }

    @Test
    fun `the nearest of two seeds wins`() {
        val w = 10; val h = 1
        val seed = BooleanArray(w).also { it[0] = true; it[9] = true }
        val result = DistanceTransform.of(seed, w, h)
        assertEquals(0, result.nearest[3])
        assertEquals(9, result.nearest[6])
        assertEquals(3f, result.distance(6), 1e-6f)
    }

    @Test
    fun `no seed at all is far everywhere`() {
        val result = DistanceTransform.of(BooleanArray(12), 4, 3)
        assertTrue(result.squared.all { it >= DistanceTransform.FAR / 2 })
    }
}
