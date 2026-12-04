package com.openvuture.palvera.ui.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Contrast guard from `docs/style-guide.md`; packed ARGB ints only, so it runs in JVM tests. */

/** Minimum WCAG 2.1 contrast ratios. Anything drawn has to clear one of these. */
object ContrastRequirement {
    const val TEXT = 4.5

    const val NON_TEXT = 3.0
}

/** WCAG 2.1 relative luminance; 0.03928 cutoff and 2.4 exponent are from the spec. */
fun relativeLuminance(argb: Int): Double {
    fun channel(value: Int): Double {
        val c = value / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    val red = channel((argb shr 16) and 0xFF)
    val green = channel((argb shr 8) and 0xFF)
    val blue = channel(argb and 0xFF)
    return 0.2126 * red + 0.7152 * green + 0.0722 * blue
}

/** WCAG 2.1 contrast ratio, always >= 1.0 regardless of which colour is lighter. */
fun contrastRatio(foreground: Int, background: Int): Double {
    val a = relativeLuminance(foreground)
    val b = relativeLuminance(background)
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)
}

/** Black or white, whichever reads better on [background]. Derives `onAccent` and `onError`. */
fun bestForegroundOn(background: Int): Int =
    if (contrastRatio(WHITE, background) >= contrastRatio(BLACK, background)) WHITE else BLACK

/** Shifts lightness the shorter way until [minRatio] is met; returns best attempt if unreachable. */
fun ensureContrast(foreground: Int, background: Int, minRatio: Double): Int {
    if (contrastRatio(foreground, background) >= minRatio) return foreground

    val hsl = argbToHsl(foreground)
    val darker = searchLightness(hsl, background, minRatio, towards = 0f)
    val lighter = searchLightness(hsl, background, minRatio, towards = 1f)

    val candidates = listOfNotNull(darker, lighter)
    if (candidates.isEmpty()) {
        // Neither end reaches the threshold. Hand back whichever extreme is closest.
        return bestForegroundOn(background)
    }
    return candidates.minBy { abs(argbToHsl(it).lightness - hsl.lightness) }
}

/** First lightness in 1% steps towards [towards] that clears [minRatio], or null. */
private fun searchLightness(
    start: Hsl,
    background: Int,
    minRatio: Double,
    towards: Float,
): Int? {
    val step = if (towards > start.lightness) STEP else -STEP
    var lightness = start.lightness + step

    while (lightness in 0f..1f) {
        val candidate = hslToArgb(start.copy(lightness = lightness))
        if (contrastRatio(candidate, background) >= minRatio) return candidate
        lightness += step
    }
    return null
}

private const val STEP = 0.01f
private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

// Own HSL conversion, not ColorUtils, so the guard is testable without Robolectric.

internal data class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

internal fun argbToHsl(argb: Int): Hsl {
    val red = ((argb shr 16) and 0xFF) / 255f
    val green = ((argb shr 8) and 0xFF) / 255f
    val blue = (argb and 0xFF) / 255f

    val maxChannel = maxOf(red, green, blue)
    val minChannel = minOf(red, green, blue)
    val delta = maxChannel - minChannel
    val lightness = (maxChannel + minChannel) / 2f

    if (delta == 0f) return Hsl(hue = 0f, saturation = 0f, lightness = lightness)

    val saturation = delta / (1f - abs(2f * lightness - 1f))
    val hue = when (maxChannel) {
        red -> 60f * (((green - blue) / delta) % 6f)
        green -> 60f * (((blue - red) / delta) + 2f)
        else -> 60f * (((red - green) / delta) + 4f)
    }
    return Hsl(hue = (hue + 360f) % 360f, saturation = saturation, lightness = lightness)
}

internal fun hslToArgb(hsl: Hsl): Int {
    val (red, green, blue) = hslToRgb(hsl)
    fun channel(value: Float): Int = (value * 255f + 0.5f).toInt()
    return (0xFF shl 24) or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
}

/** [hsl] as RGB in 0..1, for callers that keep working in floats (a shader's uniforms). */
internal fun hslToRgb(hsl: Hsl): FloatArray {
    val chroma = (1f - abs(2f * hsl.lightness - 1f)) * hsl.saturation
    val secondary = chroma * (1f - abs((hsl.hue / 60f) % 2f - 1f))
    val offset = hsl.lightness - chroma / 2f

    val (red, green, blue) = when {
        hsl.hue < 60f -> Triple(chroma, secondary, 0f)
        hsl.hue < 120f -> Triple(secondary, chroma, 0f)
        hsl.hue < 180f -> Triple(0f, chroma, secondary)
        hsl.hue < 240f -> Triple(0f, secondary, chroma)
        hsl.hue < 300f -> Triple(secondary, 0f, chroma)
        else -> Triple(chroma, 0f, secondary)
    }

    fun channel(value: Float): Float = (value + offset).coerceIn(0f, 1f)
    return floatArrayOf(channel(red), channel(green), channel(blue))
}
