package com.openvuture.palvera.launcher.live

import android.graphics.Bitmap
import android.graphics.Typeface
import android.os.SystemClock
import android.util.Log

/** The cells and glyphs an ASCII change draws from, for one picture at one size. */
internal class AsciiArt(val cells: Bitmap, val atlas: Bitmap, val levels: List<AsciiLevel>) {
    fun recycle() {
        cells.recycle()
        atlas.recycle()
    }
}

/** Null when they cannot be made; the change is then a cut. [subjectField] puts the subject first. */
@Suppress("TooGenericExceptionCaught", "LongParameterList")
internal fun buildAsciiArt(
    subjectField: Bitmap?,
    picture: Bitmap,
    width: Int,
    height: Int,
    maxTextureSize: Int,
    density: Float,
    glyphFace: Typeface,
): AsciiArt? {
    val started = SystemClock.elapsedRealtime()
    var atlas: Bitmap? = null
    return try {
        val maxCellWidth = maxTextureSize / AsciiGrid.GLYPHS.length
        val levels = AsciiGrid.levels(width, height, ASCII_FINE_CELL_DP * density.toDouble(), maxCellWidth)
        val pixels = IntArray(width * height).also { picture.getPixels(it, 0, width, 0, 0, width, height) }
        val subject = subjectField?.let { map ->
            val values = IntArray(map.width * map.height).also { map.getPixels(it, 0, map.width, 0, 0, map.width, map.height) }
            // The field's B is the signed distance to the outline, below the middle inside.
            FloatArray(values.size) { if ((values[it] and BYTE_MASK) < INSIDE_BELOW) 1f else 0f }
        }
        val sheet = AsciiCells.sheet(pixels, width, height, levels, subject, subjectField?.width ?: 0, subjectField?.height ?: 0)
        atlas = AsciiAtlas.build(levels, glyphFace)
        val art = AsciiArt(Bitmap.createBitmap(sheet.argb, sheet.width, sheet.height, Bitmap.Config.ARGB_8888), atlas, levels)
        Log.i(TAG, "ascii cells ${levels.last().columns}x${levels.last().rows} in ${SystemClock.elapsedRealtime() - started} ms")
        art
    } catch (e: RuntimeException) {
        atlas?.recycle()
        Log.w(TAG, "no ascii cells for ${width}x$height, cut instead", e)
        null
    } catch (e: OutOfMemoryError) {
        atlas?.recycle()
        Log.w(TAG, "no memory for ascii cells at ${width}x$height, cut instead", e)
        null
    }
}

private const val TAG = "AsciiArt"

/** The fine grid's cell; each coarser step is 1.7 times wider (AsciiGrid). */
private const val ASCII_FINE_CELL_DP = 6.0
private const val BYTE_MASK = 0xFF
private const val INSIDE_BELOW = 128
