package com.openvuture.palvera.launcher.outline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Holds the low-heap guided filter to the straightforward version, kept verbatim as reference. */
class MatteRefineReferenceTest {

    @Test
    fun `refine equals the reference on a random 30 x 20 picture`() {
        val w = 30; val h = 20
        val random = Random(11)
        val guide = FloatArray(w * h * 3) { random.nextFloat() }
        // A soft disc with noise on it: solid inside, solid outside, a wide soft band between.
        val matte = FloatArray(w * h) { i ->
            val dx = i % w - 15f; val dy = i / w - 10f
            ((8f - kotlin.math.sqrt(dx * dx + dy * dy)) / 4f + 0.5f + (random.nextFloat() - 0.5f) * 0.3f).coerceIn(0f, 1f)
        }
        assertSame(matte, referenceRefine(matte, guide, w, h), MatteRefine.refine(matte, guide, w, h))
    }

    @Test
    fun `refine equals the reference on pure noise and another radius`() {
        val w = 30; val h = 20
        val random = Random(5)
        val guide = FloatArray(w * h * 3) { random.nextFloat() }
        val matte = FloatArray(w * h) { random.nextFloat() }
        assertSame(matte, referenceRefine(matte, guide, w, h, radius = 2, eps = 1e-2f), MatteRefine.refine(matte, guide, w, h, radius = 2, eps = 1e-2f))
    }

    private fun assertSame(input: FloatArray, expected: FloatArray, actual: FloatArray) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) assertEquals("cell $i", expected[i], actual[i], 1e-5f)
        // Equal to an untouched matte would prove nothing about the filter.
        assertTrue("the reference must have refined something", expected.indices.count { expected[it] != input[it] } > 10)
    }

    private fun referenceRefine(matte: FloatArray, guide: FloatArray, width: Int, height: Int, radius: Int = MatteRefine.RADIUS, eps: Float = MatteRefine.EPS): FloatArray {
        require(guide.size == matte.size * 3) { "guide must be RGB on the matte's grid" }
        val soft = BooleanArray(matte.size) { matte[it] > 0.02f && matte[it] < 0.98f }
        if (soft.none { it }) return matte.copyOf()
        val reach = DistanceTransform.of(soft, width, height)
        val limit = (2.0 * radius) * (2.0 * radius)
        val band = BooleanArray(matte.size) { reach.squared[it] <= limit }

        // Only the box around the band is filtered, with the reach of two box passes around it.
        var x0 = width; var y0 = height; var x1 = -1; var y1 = -1
        for (i in band.indices) if (band[i]) {
            val x = i % width; val y = i / width
            x0 = min(x0, x); x1 = max(x1, x); y0 = min(y0, y); y1 = max(y1, y)
        }
        x0 = max(0, x0 - 2 * radius); y0 = max(0, y0 - 2 * radius)
        x1 = min(width - 1, x1 + 2 * radius); y1 = min(height - 1, y1 + 2 * radius)
        val w = x1 - x0 + 1
        val h = y1 - y0 + 1
        fun crop(source: FloatArray, channels: Int, channel: Int) =
            FloatArray(w * h) { i -> source[((y0 + i / w) * width + x0 + i % w) * channels + channel] }
        val p = crop(matte, 1, 0)
        val r = crop(guide, 3, 0)
        val g = crop(guide, 3, 1)
        val b = crop(guide, 3, 2)

        val box = ReferenceBoxMean(w, h, radius)
        val mr = box.of { r[it] }; val mg = box.of { g[it] }; val mb = box.of { b[it] }; val mp = box.of { p[it] }
        val rr = box.of { r[it] * r[it] }; val rg = box.of { r[it] * g[it] }; val rb = box.of { r[it] * b[it] }
        val gg = box.of { g[it] * g[it] }; val gb = box.of { g[it] * b[it] }; val bb = box.of { b[it] * b[it] }
        val rp = box.of { r[it] * p[it] }; val gp = box.of { g[it] * p[it] }; val bp = box.of { b[it] * p[it] }

        val ar = FloatArray(w * h); val ag = FloatArray(w * h); val ab = FloatArray(w * h); val offset = FloatArray(w * h)
        for (i in 0 until w * h) {
            // The guide's local colour covariance plus eps, and its covariance with the matte.
            val a = rr[i] - mr[i].toDouble() * mr[i] + eps
            val bq = rg[i] - mr[i].toDouble() * mg[i]
            val c = rb[i] - mr[i].toDouble() * mb[i]
            val d = gg[i] - mg[i].toDouble() * mg[i] + eps
            val e = gb[i] - mg[i].toDouble() * mb[i]
            val f = bb[i] - mb[i].toDouble() * mb[i] + eps
            val cr = rp[i] - mr[i].toDouble() * mp[i]
            val cg = gp[i] - mg[i].toDouble() * mp[i]
            val cb = bp[i] - mb[i].toDouble() * mp[i]
            // Inverse of the symmetric 3 x 3 by cofactors.
            val i00 = d * f - e * e; val i01 = c * e - bq * f; val i02 = bq * e - c * d
            val i11 = a * f - c * c; val i12 = bq * c - a * e; val i22 = a * d - bq * bq
            val det = a * i00 + bq * i01 + c * i02
            val kr = (i00 * cr + i01 * cg + i02 * cb) / det
            val kg = (i01 * cr + i11 * cg + i12 * cb) / det
            val kb = (i02 * cr + i12 * cg + i22 * cb) / det
            ar[i] = kr.toFloat(); ag[i] = kg.toFloat(); ab[i] = kb.toFloat()
            offset[i] = (mp[i] - kr * mr[i] - kg * mg[i] - kb * mb[i]).toFloat()
        }
        val mar = box.of { ar[it] }; val mag = box.of { ag[it] }; val mab = box.of { ab[it] }; val mo = box.of { offset[it] }

        val out = matte.copyOf()
        for (i in 0 until w * h) {
            val cell = (y0 + i / w) * width + x0 + i % w
            if (band[cell]) out[cell] = (mar[i] * r[i] + mag[i] * g[i] + mab[i] * b[i] + mo[i]).coerceIn(0f, 1f)
        }
        return out
    }

    /** Mean over a (2r + 1) square window, shrunk at the border, from one summed-area table per call. */
    private class ReferenceBoxMean(private val w: Int, private val h: Int, private val r: Int) {
        private val sums = DoubleArray((w + 1) * (h + 1))

        fun of(value: (Int) -> Float): FloatArray {
            val stride = w + 1
            for (y in 0 until h) {
                var row = 0.0
                for (x in 0 until w) {
                    row += value(y * w + x)
                    sums[(y + 1) * stride + x + 1] = sums[y * stride + x + 1] + row
                }
            }
            return FloatArray(w * h) { i ->
                val x = i % w; val y = i / w
                val xa = max(0, x - r); val xb = min(w - 1, x + r)
                val ya = max(0, y - r); val yb = min(h - 1, y + r)
                val s = sums[(yb + 1) * stride + xb + 1] - sums[ya * stride + xb + 1] - sums[(yb + 1) * stride + xa] + sums[ya * stride + xa]
                (s / ((xb - xa + 1) * (yb - ya + 1))).toFloat()
            }
        }
    }
}
