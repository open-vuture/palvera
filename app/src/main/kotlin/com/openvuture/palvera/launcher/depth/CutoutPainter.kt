package com.openvuture.palvera.launcher.depth

import android.graphics.Bitmap
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlinx.coroutines.ensureActive

private const val HALF = 0.5f
private const val CANCEL_CHECK_ROWS = 64

/** Row by row, so the full picture is never held as an int array next to two bitmaps. */
internal suspend fun paintCutout(fitted: Bitmap, mask: SubjectMask): Bitmap {
    val width = fitted.width
    val height = fitted.height
    // One small picture for both: the glow grid and the refiner's grid are the same.
    val smallWidth = max(1, width / GlowReach.SCALE)
    val smallHeight = max(1, height / GlowReach.SCALE)
    val small = smallPixels(fitted, smallWidth, smallHeight)
    val refiner = CutoutRefiner(small, smallWidth, smallHeight, width, height, mask)
    coroutineContext.ensureActive()
    val glow = glowOf(small, smallWidth, smallHeight, refiner.smallAlpha)

    val cutout = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val row = IntArray(width)
    for (y in 0 until height) {
        if (y % CANCEL_CHECK_ROWS == 0) coroutineContext.ensureActive()
        fitted.getPixels(row, 0, width, 0, y, width, 1)
        refiner.paintRow(row, y, glow)
        cutout.setPixels(row, 0, width, 0, y, width, 1)
    }
    return cutout
}

private fun smallPixels(fitted: Bitmap, width: Int, height: Int): IntArray {
    val small = Bitmap.createScaledBitmap(fitted, width, height, true)
    val pixels = IntArray(width * height)
    small.getPixels(pixels, 0, width, 0, 0, width, height)
    if (small !== fitted) small.recycle()
    return pixels
}

/** The glow beside the subject on the small grid; [subjectAlpha] is the refined cutout there. */
private fun glowOf(pixels: IntArray, width: Int, height: Int, subjectAlpha: FloatArray): FloatArray {
    val luminance = FloatArray(pixels.size) { i ->
        val p = pixels[i]
        maxOf(p shr RED_SHIFT and BYTE_MASK, p shr GREEN_SHIFT and BYTE_MASK, p and BYTE_MASK) / BYTE_MAX
    }
    val subject = BooleanArray(pixels.size) { subjectAlpha[it] > HALF }
    return GlowReach.alpha(luminance, width, height, subject)
}
