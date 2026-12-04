package com.openvuture.palvera.launcher.depth

/** Subject colour at its soft edge without background fringe (blur fusion, Forte and Pitie 2021). */
object ForegroundEstimate {

    /** Wide round's box radius in grid cells; about 90 full-size pixels across, as in the paper. */
    const val WIDE_RADIUS = 11

    /** Narrow round's box radius in grid cells; the paper's 6 full-size pixels round up to one. */
    const val NARROW_RADIUS = 1

    /** The local subject and background colours per cell, RGB interleaved, 0..1. */
    class Means(val subject: FloatArray, val background: FloatArray)

    /** [image] is RGB in 0..1, interleaved, on the same [width] x [height] grid as [alpha]. */
    fun means(image: FloatArray, alpha: FloatArray, width: Int, height: Int): Means {
        require(image.size == alpha.size * CHANNELS && alpha.size == width * height) { "image must be RGB on the alpha's grid" }
        val wide = blurredMeans(image, image, alpha, width, height, WIDE_RADIUS)
        // The first round's subject colour, settled per cell, is what the narrow round averages.
        val settled = FloatArray(image.size)
        for (i in alpha.indices) for (c in 0 until CHANNELS) {
            val k = i * CHANNELS + c
            settled[k] = foreground(image[k], alpha[i], wide.subject[k], wide.background[k])
        }
        val narrow = blurredMeans(settled, wide.background, alpha, width, height, NARROW_RADIUS)
        // The narrow mean at the rim can be noise (dark specks); the wide mean stands in there.
        for (i in alpha.indices) {
            val subjectTrust = (narrow.alphaMean[i] / MIN_WEIGHT).coerceAtMost(1f)
            val backgroundTrust = ((1f - narrow.alphaMean[i]) / MIN_WEIGHT).coerceAtMost(1f)
            for (c in 0 until CHANNELS) {
                val k = i * CHANNELS + c
                narrow.subject[k] = wide.subject[k] + (narrow.subject[k] - wide.subject[k]) * subjectTrust
                narrow.background[k] = wide.background[k] + (narrow.background[k] - wide.background[k]) * backgroundTrust
            }
        }
        return Means(narrow.subject, narrow.background)
    }

    /** Subject colour of one channel from the local means plus the compositing leftover. */
    fun foreground(observed: Float, alpha: Float, subjectMean: Float, backgroundMean: Float): Float =
        (subjectMean + alpha * (observed - alpha * subjectMean - (1f - alpha) * backgroundMean)).coerceIn(0f, 1f)

    private fun blurredMeans(
        subject: FloatArray,
        background: FloatArray,
        alpha: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
    ): Blurred {
        val box = BoxMean(width, height, radius)
        val alphaMean = box.of(alpha)
        val subjectMean = FloatArray(subject.size)
        val backgroundMean = FloatArray(background.size)
        val channel = FloatArray(alpha.size)
        for (c in 0 until CHANNELS) {
            for (i in alpha.indices) channel[i] = subject[i * CHANNELS + c] * alpha[i]
            val weightedSubject = box.of(channel)
            for (i in alpha.indices) channel[i] = background[i * CHANNELS + c] * (1f - alpha[i])
            val weightedBackground = box.of(channel)
            for (i in alpha.indices) {
                subjectMean[i * CHANNELS + c] = weightedSubject[i] / (alphaMean[i] + TINY)
                backgroundMean[i * CHANNELS + c] = weightedBackground[i] / (1f - alphaMean[i] + TINY)
            }
        }
        return Blurred(subjectMean, backgroundMean, alphaMean)
    }

    private class Blurred(val subject: FloatArray, val background: FloatArray, val alphaMean: FloatArray)

    private const val CHANNELS = 3
    private const val TINY = 1e-5f

    /** A window with less than this share of subject (or background) borrows the wide round's mean. */
    private const val MIN_WEIGHT = 0.15f
}
