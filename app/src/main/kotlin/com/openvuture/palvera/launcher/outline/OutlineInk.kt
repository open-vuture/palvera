package com.openvuture.palvera.launcher.outline

import com.openvuture.palvera.ui.theme.Hsl
import com.openvuture.palvera.ui.theme.argbToHsl
import com.openvuture.palvera.ui.theme.hslToRgb
import kotlin.math.min

private const val LIGHTNESS = 0.92f
private const val MAX_SATURATION = 0.35f

/** Outgoing picture's main hue, nearly white, so the line reads on the darkened stage. */
fun outlineInk(argb: Int?): FloatArray {
    val neutral = floatArrayOf(LIGHTNESS, LIGHTNESS, LIGHTNESS)
    if (argb == null) return neutral
    val hsl = argbToHsl(argb)
    // A grey has no hue to carry; one 8-bit step between channels already gives it one.
    if (hsl.saturation == 0f) return neutral
    return hslToRgb(Hsl(hsl.hue, min(hsl.saturation, MAX_SATURATION), LIGHTNESS))
}
