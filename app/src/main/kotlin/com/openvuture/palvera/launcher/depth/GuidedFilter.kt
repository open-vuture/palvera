package com.openvuture.palvera.launcher.depth

import kotlin.math.max
import kotlin.math.min

/** Fast colour-guided filter (He, Sun, Tang 2010; He and Sun 2015): fit on a small grid, apply full size. */
object GuidedFilter {

    /** Per-cell model box means on a grid: opacity = red * r + green * g + blue * b + offset. */
    class Model(
        val width: Int,
        val height: Int,
        private val red: FloatArray,
        private val green: FloatArray,
        private val blue: FloatArray,
        private val offset: FloatArray,
    ) {
        /** The opacity where [at] points on this grid, of a pixel whose colour is [r], [g], [b]. */
        internal fun alpha(at: GridSample, r: Float, g: Float, b: Float): Float =
            at.of(red) * r + at.of(green) * g + at.of(blue) * b + at.of(offset)

        fun alphaAtCell(i: Int, r: Float, g: Float, b: Float): Float = red[i] * r + green[i] * g + blue[i] * b + offset[i]
    }

    /** [guide] is RGB in 0..1, interleaved, on the same [width] x [height] grid as [matte]. */
    fun fit(guide: FloatArray, matte: FloatArray, width: Int, height: Int, radius: Int, eps: Float): Model {
        require(guide.size == matte.size * CHANNELS && matte.size == width * height) { "guide must be RGB on the matte's grid" }
        val box = BoxMean(width, height, radius)
        val r = FloatArray(matte.size) { guide[it * CHANNELS] }
        val g = FloatArray(matte.size) { guide[it * CHANNELS + 1] }
        val b = FloatArray(matte.size) { guide[it * CHANNELS + 2] }
        val means = GuideMeans(
            red = box.of(r), green = box.of(g), blue = box.of(b), matte = box.of(matte),
            redRed = box.of(product(r, r)), redGreen = box.of(product(r, g)), redBlue = box.of(product(r, b)),
            greenGreen = box.of(product(g, g)), greenBlue = box.of(product(g, b)), blueBlue = box.of(product(b, b)),
            redMatte = box.of(product(r, matte)), greenMatte = box.of(product(g, matte)), blueMatte = box.of(product(b, matte)),
        )
        means.solveInPlace(eps)
        return Model(width, height, box.of(means.redMatte), box.of(means.greenMatte), box.of(means.blueMatte), box.of(means.matte))
    }

    private fun product(first: FloatArray, second: FloatArray) = FloatArray(first.size) { first[it] * second[it] }

    private const val CHANNELS = 3
}

/** Box means the colour-guided model is fitted from; shared by GuidedFilter and MatteRefine. */
@Suppress("LongParameterList")
internal class GuideMeans(
    val red: FloatArray,
    val green: FloatArray,
    val blue: FloatArray,
    val matte: FloatArray,
    val redRed: FloatArray,
    val redGreen: FloatArray,
    val redBlue: FloatArray,
    val greenGreen: FloatArray,
    val greenBlue: FloatArray,
    val blueBlue: FloatArray,
    val redMatte: FloatArray,
    val greenMatte: FloatArray,
    val blueMatte: FloatArray,
) {
    /** Solves every cell in place: the *Matte arrays become slopes, [matte] the offset. */
    fun solveInPlace(eps: Float) {
        for (i in matte.indices) {
            val mr = red[i].toDouble(); val mg = green[i].toDouble(); val mb = blue[i].toDouble()
            val mp = matte[i].toDouble()
            // Guide colour covariance plus eps (symmetric 3 x 3), and its covariance with the matte.
            val c00 = redRed[i] - mr * mr + eps
            val c01 = redGreen[i] - mr * mg
            val c02 = redBlue[i] - mr * mb
            val c11 = greenGreen[i] - mg * mg + eps
            val c12 = greenBlue[i] - mg * mb
            val c22 = blueBlue[i] - mb * mb + eps
            val withRed = redMatte[i] - mr * mp
            val withGreen = greenMatte[i] - mg * mp
            val withBlue = blueMatte[i] - mb * mp
            // Its inverse by cofactors.
            val i00 = c11 * c22 - c12 * c12; val i01 = c02 * c12 - c01 * c22; val i02 = c01 * c12 - c02 * c11
            val i11 = c00 * c22 - c02 * c02; val i12 = c01 * c02 - c00 * c12; val i22 = c00 * c11 - c01 * c01
            val determinant = c00 * i00 + c01 * i01 + c02 * i02
            val kRed = (i00 * withRed + i01 * withGreen + i02 * withBlue) / determinant
            val kGreen = (i01 * withRed + i11 * withGreen + i12 * withBlue) / determinant
            val kBlue = (i02 * withRed + i12 * withGreen + i22 * withBlue) / determinant
            redMatte[i] = kRed.toFloat(); greenMatte[i] = kGreen.toFloat(); blueMatte[i] = kBlue.toFloat()
            matte[i] = (mp - kRed * mr - kGreen * mg - kBlue * mb).toFloat()
        }
    }
}

/** Mean over a (2r + 1) window, shrunk at the border; running sums keep the cost independent of r. */
internal class BoxMean(private val width: Int, private val height: Int, private val radius: Int) {
    private val rowSums = FloatArray(width * height)
    private val columnSum = DoubleArray(width)
    private val spanX = IntArray(width) { min(width - 1, it + radius) - max(0, it - radius) + 1 }
    private val spanY = IntArray(height) { min(height - 1, it + radius) - max(0, it - radius) + 1 }

    fun of(values: FloatArray): FloatArray {
        for (y in 0 until height) {
            val base = y * width
            var sum = 0.0
            for (x in 0 until min(radius, width)) sum += values[base + x]
            for (x in 0 until width) {
                if (x + radius < width) sum += values[base + x + radius]
                if (x - radius - 1 >= 0) sum -= values[base + x - radius - 1]
                rowSums[base + x] = sum.toFloat()
            }
        }
        val out = FloatArray(width * height)
        columnSum.fill(0.0)
        for (y in 0 until min(radius, height)) for (x in 0 until width) columnSum[x] += rowSums[y * width + x]
        for (y in 0 until height) {
            val entering = y + radius
            val leaving = y - radius - 1
            for (x in 0 until width) {
                if (entering < height) columnSum[x] += rowSums[entering * width + x]
                if (leaving >= 0) columnSum[x] -= rowSums[leaving * width + x]
                out[y * width + x] = (columnSum[x] / (spanX[x] * spanY[y])).toFloat()
            }
        }
        return out
    }
}

/** Bilinear weights on a grid, edges held; one reused instance so the full-size pass allocates nothing. */
internal class GridSample(private val width: Int, private val height: Int) {
    private var topLeft = 0
    private var topRight = 0
    private var bottomLeft = 0
    private var bottomRight = 0
    private var fx = 0f
    private var fy = 0f

    fun moveTo(gx: Float, gy: Float) {
        val x = gx.coerceIn(0f, (width - 1).toFloat())
        val y = gy.coerceIn(0f, (height - 1).toFloat())
        val left = x.toInt(); val top = y.toInt()
        val right = min(left + 1, width - 1); val bottom = min(top + 1, height - 1)
        topLeft = top * width + left; topRight = top * width + right
        bottomLeft = bottom * width + left; bottomRight = bottom * width + right
        fx = x - left; fy = y - top
    }

    fun of(values: FloatArray): Float {
        val upper = values[topLeft] + (values[topRight] - values[topLeft]) * fx
        val lower = values[bottomLeft] + (values[bottomRight] - values[bottomLeft]) * fx
        return upper + (lower - upper) * fy
    }

    /** The same weights over an interleaved array of three values per cell, at [channel]. */
    fun ofRgb(values: FloatArray, channel: Int): Float {
        val tl = values[topLeft * 3 + channel]; val tr = values[topRight * 3 + channel]
        val bl = values[bottomLeft * 3 + channel]; val br = values[bottomRight * 3 + channel]
        val upper = tl + (tr - tl) * fx
        val lower = bl + (br - bl) * fx
        return upper + (lower - upper) * fy
    }
}
