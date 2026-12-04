package com.openvuture.palvera.launcher.outline

import com.openvuture.palvera.launcher.depth.GuideMeans
import kotlin.math.max
import kotlin.math.min

// Ported from Velumeron's assets/scripts/subject-map.py (`refine_matte`), after WallpaperFx by
// Diego Malagrida (pocket-dots, GPL-3.0).
/** Guided filter (He, Sun, Tang 2010) snaps the 320-cell U²-Net matte to the picture's edges. */
object MatteRefine {

    const val RADIUS = 3
    const val EPS = 1e-3f

    /** [guide] is interleaved RGB 0..1 on the matte grid; arrays reused to keep the heap peak small. */
    fun refine(matte: FloatArray, guide: FloatArray, width: Int, height: Int, radius: Int = RADIUS, eps: Float = EPS): FloatArray {
        require(guide.size == matte.size * 3) { "guide must be RGB on the matte's grid" }
        val band = bandOf(matte, width, height, radius) ?: return matte.copyOf()

        // Only the box around the band is filtered, with the reach of two box passes around it.
        var x0 = width; var y0 = height; var x1 = -1; var y1 = -1
        for (i in band.indices) if (band[i]) {
            val x = i % width; val y = i / width
            x0 = min(x0, x); x1 = max(x1, x); y0 = min(y0, y); y1 = max(y1, y)
        }
        x0 = max(0, x0 - 2 * radius); y0 = max(0, y0 - 2 * radius)
        x1 = min(width - 1, x1 + 2 * radius); y1 = min(height - 1, y1 + 2 * radius)
        val crop = Crop(x0, y0, x1 - x0 + 1, y1 - y0 + 1, width)
        val r = { i: Int -> guide[crop.cell(i) * 3] }
        val g = { i: Int -> guide[crop.cell(i) * 3 + 1] }
        val b = { i: Int -> guide[crop.cell(i) * 3 + 2] }
        val p = { i: Int -> matte[crop.cell(i)] }

        val box = BoxMean(crop.w, crop.h, radius)
        // ar, ag, ab and the offset, then replaced in place by their own box means.
        val coefficients = coefficients(box, r, g, b, p, eps)
        for (k in coefficients) box.into(k)
        val (mar, mag, mab, mo) = coefficients

        val out = matte.copyOf()
        for (i in 0 until crop.w * crop.h) {
            val cell = crop.cell(i)
            if (band[cell]) out[cell] = (mar[i] * r(i) + mag[i] * g(i) + mab[i] * b(i) + mo[i]).coerceIn(0f, 1f)
        }
        return out
    }

    /** The cells within two radii of the soft edge, or null without one; the distances die here. */
    private fun bandOf(matte: FloatArray, width: Int, height: Int, radius: Int): BooleanArray? {
        val soft = BooleanArray(matte.size) { matte[it] > SOFT_LOW && matte[it] < SOFT_HIGH }
        if (soft.none { it }) return null
        val reach = DistanceTransform.of(soft, width, height)
        val limit = (2.0 * radius) * (2.0 * radius)
        return BooleanArray(matte.size) { reach.squared[it] <= limit }
    }

    /** Per-cell linear model (ar, ag, ab, offset), written over the box means of the products. */
    @Suppress("LongParameterList")
    private fun coefficients(
        box: BoxMean,
        r: (Int) -> Float,
        g: (Int) -> Float,
        b: (Int) -> Float,
        p: (Int) -> Float,
        eps: Float,
    ): List<FloatArray> {
        val means = GuideMeans(
            red = box.of(r), green = box.of(g), blue = box.of(b), matte = box.of(p),
            redRed = box.of { r(it) * r(it) }, redGreen = box.of { r(it) * g(it) }, redBlue = box.of { r(it) * b(it) },
            greenGreen = box.of { g(it) * g(it) }, greenBlue = box.of { g(it) * b(it) }, blueBlue = box.of { b(it) * b(it) },
            redMatte = box.of { r(it) * p(it) }, greenMatte = box.of { g(it) * p(it) }, blueMatte = box.of { b(it) * p(it) },
        )
        means.solveInPlace(eps)
        return listOf(means.redMatte, means.greenMatte, means.blueMatte, means.matte)
    }

    /** The filtered box inside the full grid of [width] columns. */
    private class Crop(val x0: Int, val y0: Int, val w: Int, val h: Int, val width: Int) {
        fun cell(i: Int) = (y0 + i / w) * width + x0 + i % w
    }

    /** Mean over a (2r + 1) square window, shrunk at the border, from one summed-area table per call. */
    private class BoxMean(private val w: Int, private val h: Int, private val r: Int) {
        private val sums = DoubleArray((w + 1) * (h + 1))

        fun of(value: (Int) -> Float): FloatArray = FloatArray(w * h).also { fill(value, it) }

        /** [values] replaced by their own box means: the table is complete before any is written. */
        fun into(values: FloatArray) = fill({ values[it] }, values)

        private fun fill(value: (Int) -> Float, target: FloatArray) {
            val stride = w + 1
            for (y in 0 until h) {
                var row = 0.0
                for (x in 0 until w) {
                    row += value(y * w + x)
                    sums[(y + 1) * stride + x + 1] = sums[y * stride + x + 1] + row
                }
            }
            for (i in 0 until w * h) {
                val x = i % w; val y = i / w
                val xa = max(0, x - r); val xb = min(w - 1, x + r)
                val ya = max(0, y - r); val yb = min(h - 1, y + r)
                val s = sums[(yb + 1) * stride + xb + 1] - sums[ya * stride + xb + 1] - sums[(yb + 1) * stride + xa] + sums[ya * stride + xa]
                target[i] = (s / ((xb - xa + 1) * (yb - ya + 1))).toFloat()
            }
        }
    }

    private const val SOFT_LOW = 0.02f
    private const val SOFT_HIGH = 0.98f
}
