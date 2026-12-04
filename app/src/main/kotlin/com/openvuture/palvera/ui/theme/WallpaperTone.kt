package com.openvuture.palvera.ui.theme

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Pixels weighted by colourfulness so a grey sky does not drown a red roof; packed as ARGB. */
fun toneOf(pixels: IntArray): Int {
    if (pixels.isEmpty()) return hslToArgb(Hsl(0f, 0f, 0f))
    var x = 0.0
    var y = 0.0
    var chroma = 0.0
    var lightness = 0.0
    for (pixel in pixels) {
        val hsl = argbToHsl(pixel)
        // Chroma rather than HSL saturation: a near-black pixel has full saturation and no colour.
        val c = hsl.saturation * (1f - abs(2f * hsl.lightness - 1f))
        val radians = Math.toRadians(hsl.hue.toDouble())
        x += cos(radians) * c
        y += sin(radians) * c
        chroma += c
        lightness += hsl.lightness
    }
    val hue = ((Math.toDegrees(atan2(y, x)) + FULL_TURN) % FULL_TURN).toFloat()
    return hslToArgb(Hsl(hue, (chroma / pixels.size).toFloat().coerceIn(0f, 1f), (lightness / pixels.size).toFloat()))
}

/** Light greys first, then red to violet, then dark greys. */
fun colourOrderOf(tone: Int): Float {
    val hsl = argbToHsl(tone)
    return when {
        hsl.saturation >= COLOURFUL -> RAINBOW + hsl.hue / FULL_TURN.toFloat()
        hsl.lightness >= LIGHT -> WHITE + (1f - hsl.lightness)
        else -> DARK + (1f - hsl.lightness)
    }
}

private const val FULL_TURN = 360.0

/** Mean chroma at which a picture counts as having a colour at all. */
private const val COLOURFUL = 0.08f

/** Mean lightness at which a colourless picture counts as light. */
private const val LIGHT = 0.6f

private const val WHITE = 0f
private const val RAINBOW = 1f
private const val DARK = 2f
