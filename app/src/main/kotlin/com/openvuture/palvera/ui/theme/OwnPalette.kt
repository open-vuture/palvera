package com.openvuture.palvera.ui.theme

import com.openvuture.palvera.launcher.MainColour
import com.openvuture.palvera.launcher.WallpaperTones

/** Wallpaper-like tones from the user's colour: main, golden-angle contrast, 60% saturation help, shades. */
fun ownColourTones(picked: Int): WallpaperTones {
    val main = argbToHsl(picked)
    fun tone(hue: Float = main.hue, saturation: Float = main.saturation, lightness: Float = main.lightness) =
        hslToArgb(Hsl((hue % FULL_TURN + FULL_TURN) % FULL_TURN, saturation.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f)))

    val contrast = tone(hue = main.hue + GOLDEN_ANGLE)
    val help = tone(saturation = main.saturation * HELP_SATURATION)
    val shades = SHADE_STEPS.map { step -> tone(lightness = main.lightness + step) }
    return WallpaperTones(
        primary = picked,
        secondary = contrast,
        tertiary = help,
        measuredMain = MainColour(main.hue, main.saturation),
        swatches = listOf(picked, help, contrast) + shades,
    )
}

private const val FULL_TURN = 360f
private const val GOLDEN_ANGLE = 137.5f
private const val HELP_SATURATION = 0.6f

/** Lightness steps of the main colour shown beside it: a lighter and a darker shade. */
private val SHADE_STEPS = listOf(0.18f, -0.18f)
