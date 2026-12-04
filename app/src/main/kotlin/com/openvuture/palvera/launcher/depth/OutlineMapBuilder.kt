package com.openvuture.palvera.launcher.depth

import android.graphics.Bitmap
import com.openvuture.palvera.launcher.outline.MatteRefine
import com.openvuture.palvera.launcher.outline.TransitionMaps

/** Seconds of CPU; only call from `prepare`. */
internal fun buildOutlineMaps(fitted: Bitmap, mask: SubjectMask, seed: Long): TransitionMaps? {
    val (w, h) = TransitionMaps.mapSize(fitted.width, fitted.height)
    // Its own call, so the guide and the raw matte are gone before the maps are built.
    return TransitionMaps.build(refinedMatte(fitted, mask, w, h), w, h, seed)
}

private fun refinedMatte(fitted: Bitmap, mask: SubjectMask, w: Int, h: Int): FloatArray {
    val guide = guideOf(fitted, w, h)
    // Refined near the cutout edge, not pixel-exact: a line on a smaller map does not need it.
    val matte = FloatArray(w * h) { i -> mask.alphaAt(i % w, i / w, w, h) / BYTE_MAX }
    return MatteRefine.refine(matte, guide, w, h)
}

/** The picture at map size as interleaved RGB in 0..1; the int pixels go when this returns. */
private fun guideOf(fitted: Bitmap, w: Int, h: Int): FloatArray {
    val small = Bitmap.createScaledBitmap(fitted, w, h, true)
    val pixels = IntArray(w * h)
    small.getPixels(pixels, 0, w, 0, 0, w, h)
    if (small !== fitted) small.recycle()
    return rgbGuide(pixels)
}
