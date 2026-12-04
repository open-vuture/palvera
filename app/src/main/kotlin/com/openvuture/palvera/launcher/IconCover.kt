package com.openvuture.palvera.launcher

import kotlin.math.floor
import kotlin.math.max

/** Where an icon's own plate sits, and the share of the icon square its longer side should span. */
internal data class IconCover(val plate: IconContent, val share: Float)

/** Scale that puts the outline wholly on an icon's own plate (solid pixels only); null if no plate. */
internal fun coverScale(
    alpha: IntArray,
    probeSize: Int,
    /** The outline's corner radius as a share of the icon's side: 0 square, 0.5 round. */
    cornerFraction: Float,
): IconCover? {
    // A fixed Block radius on a tiny icon can exceed half its side.
    val corner = cornerFraction.coerceIn(0f, 0.5f)
    return coverScale(alpha, probeSize) { x, y -> insideRoundedSquare(x, y, 1f, corner) }
}

/** The same, for any outline: [inside] answers for a point on the unit square. */
internal fun coverScale(
    alpha: IntArray,
    probeSize: Int,
    inside: (Float, Float) -> Boolean,
): IconCover? {
    val plate = contentOf(alpha, SOLID_ALPHA) ?: return null
    val longest = max(plate.width, plate.height) * probeSize

    var scale = 1f
    while (scale <= MAX_COVER_SCALE + 1e-4f) {
        if (covers(alpha, probeSize, plate, inside, longest, scale)) return IconCover(plate, scale)
        scale += COVER_STEP
    }
    return null
}

private fun covers(
    alpha: IntArray,
    probeSize: Int,
    content: IconContent,
    inside: (Float, Float) -> Boolean,
    longest: Float,
    scale: Float,
): Boolean {
    val half = probeSize / 2f
    val centreX = content.centerX * probeSize
    val centreY = content.centerY * probeSize
    var samples = 0

    for (y in 0 until probeSize) {
        for (x in 0 until probeSize) {
            val px = x + 0.5f
            val py = y + 0.5f
            if (!inside(px / probeSize, py / probeSize)) continue
            samples++

            // Floored, not truncated: truncation folds -0.5 onto column 0 and counts it as plate.
            val sourceX = floor(centreX + (px - half) * longest / (scale * probeSize)).toInt()
            val sourceY = floor(centreY + (py - half) * longest / (scale * probeSize)).toInt()
            val solid = sourceX in 0 until probeSize && sourceY in 0 until probeSize &&
                alpha[sourceY * probeSize + sourceX] >= SOLID_ALPHA
            // No tolerance: one missed probe pixel is a visible nick in the corner of a large icon.
            if (!solid) return false
        }
    }
    return samples > 0
}

internal fun insideRoundedSquare(x: Float, y: Float, side: Float, radius: Float): Boolean {
    if (x < 0f || y < 0f || x > side || y > side) return false
    val nearestX = x.coerceIn(radius, side - radius)
    val nearestY = y.coerceIn(radius, side - radius)
    val dx = x - nearestX
    val dy = y - nearestY
    return dx * dx + dy * dy <= radius * radius
}

/** ~1.42 covers a circle under a square outline; past that the icon loses its own design. */
private const val MAX_COVER_SCALE = 1.45f
private const val COVER_STEP = 0.05f

/** A shadow or an anti-aliased rim is not plate. */
private const val SOLID_ALPHA = 200

