package com.openvuture.palvera.launcher.depth

import kotlin.math.max
import kotlin.math.roundToInt

/** Mask to cutout pixels; neighbour work runs on the quarter-size [small], full size row by row. */
class CutoutRefiner(
    private val small: IntArray,
    private val smallWidth: Int,
    private val smallHeight: Int,
    private val width: Int,
    private val height: Int,
    mask: SubjectMask,
) {

    private val sample = GridSample(smallWidth, smallHeight)
    private val model: GuidedFilter.Model
    private val means: ForegroundEstimate.Means

    /** The refined opacity on the small grid, 0..1. */
    val smallAlpha: FloatArray

    init {
        require(small.size == smallWidth * smallHeight) { "small picture must be $smallWidth x $smallHeight, got ${small.size}" }
        val colours = rgbGuide(small)
        val matte = FloatArray(small.size) { i ->
            mask.opacity((i % smallWidth + HALF) / smallWidth, (i / smallWidth + HALF) / smallHeight)
        }
        model = GuidedFilter.fit(colours, matte, smallWidth, smallHeight, RADIUS, EPS)
        smallAlpha = FloatArray(small.size) { i ->
            stretched(model.alphaAtCell(i, colours[i * RGB_CHANNELS], colours[i * RGB_CHANNELS + 1], colours[i * RGB_CHANNELS + 2]))
        }
        means = ForegroundEstimate.means(colours, smallAlpha, smallWidth, smallHeight)
    }

    /** Row [y] as cutout pixels: max of subject opacity and [glow]'s; glow keeps the picture's colour. */
    fun paintRow(row: IntArray, y: Int, glow: FloatArray?) {
        val gy = (y + HALF) * smallHeight / height - HALF
        val xScale = smallWidth.toFloat() / width
        for (x in 0 until width) {
            val pixel = row[x]
            val r = (pixel shr RED_SHIFT and BYTE_MASK) / BYTE_MAX
            val g = (pixel shr GREEN_SHIFT and BYTE_MASK) / BYTE_MAX
            val b = (pixel and BYTE_MASK) / BYTE_MAX
            sample.moveTo((x + HALF) * xScale - HALF, gy)
            val subject = stretched(model.alpha(sample, r, g, b))
            val glowAlpha = if (glow == null) 0f else sample.of(glow)
            val alpha = (max(subject, glowAlpha) * BYTE_MASK).roundToInt()
            // Transparent pixels lose their colour too, which is what lets the PNG compress.
            row[x] = when {
                alpha == 0 -> 0
                subject >= 1f || glowAlpha >= subject -> (alpha shl ALPHA_SHIFT) or (pixel and RGB)
                else -> (alpha shl ALPHA_SHIFT) or decontaminated(r, g, b, subject)
            }
        }
    }

    /** The subject's own colour at the pixel [sample] points to, as 0xRRGGBB. */
    private fun decontaminated(r: Float, g: Float, b: Float, alpha: Float): Int {
        val red = channel(r, alpha, 0)
        val green = channel(g, alpha, 1)
        val blue = channel(b, alpha, 2)
        return (red shl RED_SHIFT) or (green shl GREEN_SHIFT) or blue
    }

    private fun channel(observed: Float, alpha: Float, channel: Int): Int {
        val subjectMean = sample.ofRgb(means.subject, channel)
        val backgroundMean = sample.ofRgb(means.background, channel)
        val estimate = ForegroundEstimate.foreground(observed, alpha, subjectMean, backgroundMean)
        return (estimate * BYTE_MASK).roundToInt()
    }

    companion object {
        /** 4 small cells = 16 full-size px, wider than the mask's soft band on a phone screen. */
        const val RADIUS = 4

        /** Chosen by eye between 2e-4 (ragged rim) and 2e-3 (halo). */
        const val EPS = 5e-4f

        /** Stretching CUT_LOW..CUT_HIGH to 0..1 clears the texture film and sharpens the edge. */
        const val CUT_LOW = 0.25f
        const val CUT_HIGH = 0.75f

        fun stretched(value: Float): Float = ((value - CUT_LOW) / (CUT_HIGH - CUT_LOW)).coerceIn(0f, 1f)

        private const val HALF = 0.5f
        private const val ALPHA_SHIFT = 24
        private const val RGB = 0x00FFFFFF
    }
}
