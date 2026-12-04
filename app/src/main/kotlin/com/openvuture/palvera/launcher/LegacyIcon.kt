package com.openvuture.palvera.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable

/** Legacy bitmaps state no safe zone, so their artwork is measured and normalised. */
data class IconContent(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    val coverage: Float get() = width * height

    /** Full-bleed artwork is its own plate; shrinking it onto another reads as a mistake. */
    val isFullBleed: Boolean get() = coverage >= FULL_BLEED_COVERAGE

    private companion object {
        const val FULL_BLEED_COVERAGE = 0.86f
    }
}

/** Fixed low resolution: a bounding box gains nothing from more pixels, and it is cached. */
fun measureIconContent(icon: Drawable): IconContent? = contentOf(probeAlpha(icon))

fun probeAlpha(icon: Drawable): IntArray {
    val probe = Bitmap.createBitmap(PROBE_SIZE, PROBE_SIZE, Bitmap.Config.ARGB_8888)
    icon.setBounds(0, 0, PROBE_SIZE, PROBE_SIZE)
    icon.draw(Canvas(probe))

    val pixels = IntArray(PROBE_SIZE * PROBE_SIZE)
    probe.getPixels(pixels, 0, PROBE_SIZE, 0, 0, PROBE_SIZE, PROBE_SIZE)
    probe.recycle()
    for (index in pixels.indices) pixels[index] = pixels[index] ushr 24
    return pixels
}

fun contentOf(alpha: IntArray, threshold: Int = OPAQUE_ENOUGH): IconContent? {
    var left = PROBE_SIZE
    var top = PROBE_SIZE
    var right = -1
    var bottom = -1

    for (y in 0 until PROBE_SIZE) {
        for (x in 0 until PROBE_SIZE) {
            if (alpha[y * PROBE_SIZE + x] < threshold) continue

            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
    }

    if (right < left || bottom < top) return null

    val span = PROBE_SIZE.toFloat()
    return IconContent(
        left = left / span,
        top = top / span,
        right = (right + 1) / span,
        bottom = (bottom + 1) / span,
    )
}

/** Enough resolution for a bounding box, cheap enough to run on the first paint of an icon. */
const val PROBE_SIZE = 48

/** Anti-aliased edges and drop shadows are not artwork; they would grow every box to the full square. */
private const val OPAQUE_ENOUGH = 24
