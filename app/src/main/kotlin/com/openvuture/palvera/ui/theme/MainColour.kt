package com.openvuture.palvera.ui.theme

import com.openvuture.palvera.launcher.MainColour
import kotlin.math.min

/** Port of Velumeron's image_main_colour: counted by area, brown/olive gives way to the next family. */
fun mainColourOfPixels(pixels: IntArray): MainColour? {
    val bins = FloatArray(BIN_COUNT)
    val saturations = Array(BIN_COUNT) { mutableListOf<Float>() }
    for (pixel in pixels) {
        val chroma = chromaOf(pixel)
        if (chroma < MIN_CHROMA) continue
        val hsl = argbToHsl(pixel)
        val bin = binOf(hsl.hue)
        bins[bin] += min(chroma, FULL_CHROMA) / FULL_CHROMA
        saturations[bin] += hsl.saturation
    }
    return peakOf(bins, saturations)
}

/** Platform colours come most common first, so rank counts as well as chroma. */
fun mainColourOfTones(colors: List<Int>): MainColour? {
    val bins = FloatArray(BIN_COUNT)
    val saturations = Array(BIN_COUNT) { mutableListOf<Float>() }
    colors.forEachIndexed { index, color ->
        val chroma = chromaOf(color)
        if (chroma < MIN_CHROMA) return@forEachIndexed
        val hsl = argbToHsl(color)
        val bin = binOf(hsl.hue)
        val rank = (colors.size - index).toFloat() / colors.size
        bins[bin] += min(chroma, FULL_CHROMA) / FULL_CHROMA * rank
        saturations[bin] += hsl.saturation
    }
    return peakOf(bins, saturations)
}

/** Families at least two bins (20°) apart, so one colour does not fill the band thrice. */
fun swatchesOfPixels(pixels: IntArray, count: Int = SWATCH_COUNT): List<Int> {
    val weights = FloatArray(BIN_COUNT)
    val red = FloatArray(BIN_COUNT)
    val green = FloatArray(BIN_COUNT)
    val blue = FloatArray(BIN_COUNT)
    for (pixel in pixels) {
        val chroma = chromaOf(pixel)
        if (chroma < MIN_CHROMA) continue
        val bin = binOf(argbToHsl(pixel).hue)
        val weight = min(chroma, FULL_CHROMA) / FULL_CHROMA
        weights[bin] += weight
        red[bin] += weight * ((pixel shr 16) and 0xFF)
        green[bin] += weight * ((pixel shr 8) and 0xFF)
        blue[bin] += weight * (pixel and 0xFF)
    }
    val chosen = mutableListOf<Int>()
    for (bin in weights.indices.sortedByDescending { weights[it] }) {
        if (weights[bin] <= 0f || chosen.size == count) break
        if (chosen.any { binDistance(it, bin) < SWATCH_SEPARATION }) continue
        chosen += bin
    }
    return chosen.map { bin ->
        val w = weights[bin]
        (0xFF shl 24) or ((red[bin] / w).toInt() shl 16) or ((green[bin] / w).toInt() shl 8) or (blue[bin] / w).toInt()
    }
}

private fun binDistance(a: Int, b: Int) = minOf((a - b + BIN_COUNT) % BIN_COUNT, (b - a + BIN_COUNT) % BIN_COUNT)

/** Whether a hue darkens into brown or olive rather than into a dark version of itself. */
internal fun inBrownBand(hue: Float) = hue in BROWN_BAND

private fun peakOf(bins: FloatArray, saturations: Array<MutableList<Float>>): MainColour? {
    // Neighbouring bins count half, so one family split across a bin edge is not outvoted.
    val smooth = FloatArray(BIN_COUNT) { bin ->
        bins[bin] + 0.5f * (bins[(bin + BIN_COUNT - 1) % BIN_COUNT] + bins[(bin + 1) % BIN_COUNT])
    }
    var peak = smooth.indices.maxByOrNull { smooth[it] } ?: return null
    if (smooth[peak] <= 0f) return null

    if (inBrownBand(centreOf(peak))) {
        val clean = smooth.indices.filterNot { inBrownBand(centreOf(it)) }.maxByOrNull { smooth[it] }
        if (clean != null && smooth[clean] >= BROWN_SWAP * smooth[peak]) peak = clean
    }

    // The family's typical saturation, not its loudest pixel.
    val family = (saturations[(peak + BIN_COUNT - 1) % BIN_COUNT] + saturations[peak] +
        saturations[(peak + 1) % BIN_COUNT]).sorted()
    val saturation = if (family.isEmpty()) 0f else family[family.size / 2]
    return MainColour(hue = centreOf(peak), saturation = saturation)
}

/** Max minus min channel, 0 to 1: how much colour a pixel visibly carries, whatever its lightness. */
private fun chromaOf(argb: Int): Float {
    val red = (argb shr 16) and 0xFF
    val green = (argb shr 8) and 0xFF
    val blue = argb and 0xFF
    return (maxOf(red, green, blue) - minOf(red, green, blue)) / 255f
}

private fun binOf(hue: Float) = (hue / BIN_DEGREES).toInt().coerceIn(0, BIN_COUNT - 1)

private fun centreOf(bin: Int) = (bin + 0.5f) * BIN_DEGREES

private const val BIN_COUNT = 36
private const val BIN_DEGREES = 360f / BIN_COUNT
private const val MIN_CHROMA = 0.02f
private const val FULL_CHROMA = 0.12f
private val BROWN_BAND = 18f..80f
private const val BROWN_SWAP = 0.35f
private const val SWATCH_COUNT = 4
private const val SWATCH_SEPARATION = 2
