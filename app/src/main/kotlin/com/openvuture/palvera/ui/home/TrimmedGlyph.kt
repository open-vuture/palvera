package com.openvuture.palvera.ui.home

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

internal class TrimmedGlyph(val image: ImageBitmap, val bounds: GlyphBounds)

internal data class GlyphBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val topLeft: IntOffset get() = IntOffset(left, top)
    val size: IntSize get() = IntSize(width, height)
}

/** Null for a glyph with nothing drawn, so the caller falls back as it does for a missing one. */
internal fun trimmedGlyph(bitmap: Bitmap): TrimmedGlyph? {
    // getPixels throws on a hardware bitmap.
    val readable = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null else bitmap
    val pixels = IntArray(readable.width * readable.height)
    readable.getPixels(pixels, 0, readable.width, 0, 0, readable.width, readable.height)
    val bounds = opaqueBounds(pixels, readable.width, readable.height) ?: return null
    return TrimmedGlyph(readable.asImageBitmap(), bounds)
}

/** Edge antialiasing below [ALPHA_FLOOR] is ignored, or a faint fringe would decide the size. */
internal fun opaqueBounds(pixels: IntArray, width: Int, height: Int): GlyphBounds? {
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) {
        for (x in 0 until width) {
            if (pixels[y * width + x] ushr 24 < ALPHA_FLOOR) continue
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
    }
    if (right < 0) return null
    return GlyphBounds(left, top, right + 1, bottom + 1)
}

private const val ALPHA_FLOOR = 24
