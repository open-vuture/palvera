package com.openvuture.palvera.launcher.live

import android.app.WallpaperColors
import android.graphics.Bitmap
import android.os.Build
import com.openvuture.palvera.launcher.WallpaperLibrary
import com.openvuture.palvera.launcher.MainColour
import com.openvuture.palvera.ui.theme.mainColourOfPixels
import com.openvuture.palvera.ui.theme.swatchesOfPixels

/** Colours measured once per picture, both orientations ahead of a turn, so the switch is instant. */
internal class WallpaperColourCache(private val library: WallpaperLibrary) {

    class Measured(val colours: WallpaperColors, val main: MainColour?, val swatches: List<Int>)

    private val measured = HashMap<String, Measured>()

    /** Already measured, or null: never loads. */
    fun cached(entryId: String): Measured? = measured[entryId]

    /** Measures [entryId] unless it already is; null when its picture cannot be read, or below API 27. */
    suspend fun measure(entryId: String): Measured? {
        measured[entryId]?.let { return it }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
        val still = library.load(entryId, COLOUR_EDGE) ?: return null
        return try {
            val pixels = samplePixels(still)
            Measured(WallpaperColors.fromBitmap(still), mainColourOfPixels(pixels), swatchesOfPixels(pixels))
                .also { measured[entryId] = it }
        } finally {
            still.recycle()
        }
    }

    /** Keeps only [entryIds]: a picture no longer chosen does not need its colours. */
    fun retain(entryIds: Set<String>) {
        measured.keys.retainAll(entryIds)
    }

    private companion object {
        const val COLOUR_EDGE = 256
    }
}

/** A [SAMPLE_EDGE]-square sample of [still], enough to count its colours by area. */
private fun samplePixels(still: Bitmap): IntArray {
    val sample = Bitmap.createScaledBitmap(still, SAMPLE_EDGE, SAMPLE_EDGE, true)
    val pixels = IntArray(SAMPLE_EDGE * SAMPLE_EDGE)
    sample.getPixels(pixels, 0, SAMPLE_EDGE, 0, 0, SAMPLE_EDGE, SAMPLE_EDGE)
    if (sample !== still) sample.recycle()
    return pixels
}

private const val SAMPLE_EDGE = 64
