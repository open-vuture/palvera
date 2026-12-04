package com.openvuture.palvera.ui.theme

import com.openvuture.palvera.launcher.WallpaperTones

/** Velumeron Zen model: grounds mix toward the main colour, not the loudest tone (brown). */
fun wallpaperPalette(tones: WallpaperTones, darkTheme: Boolean): Palette? {
    val main = tones.measuredMain ?: mainColourOfTones(tones.all) ?: return null
    val base = if (darkTheme) Palette.FallbackDark else Palette.FallbackLight

    // Grey plus a share of the main colour, at each role's own lightness.
    val mainSaturation = main.saturation.coerceIn(GROUND_FLOOR, GROUND_CAP)
    val groundSaturation = GROUND_TINT + GROUND_MIX * (mainSaturation - GROUND_TINT)
    val inkSaturation = GROUND_TINT + INK_MIX * (mainSaturation - GROUND_TINT)

    fun ground(lightness: Float): Int {
        // A warm main colour that found no other family to give way to: a warm charcoal, not brown.
        val saturation = if (inBrownBand(main.hue) && lightness < BROWN_MAX_LIGHTNESS) {
            minOf(groundSaturation, BROWN_MAX_SATURATION)
        } else {
            groundSaturation
        }
        return hslToArgb(Hsl(main.hue, saturation, lightness))
    }
    fun tone(saturation: Float, lightness: Float) = hslToArgb(Hsl(main.hue, saturation, lightness))

    val surface = ground(if (darkTheme) DARK_SURFACE_LIGHTNESS else LIGHT_SURFACE_LIGHTNESS)
    val onSurface = tone(inkSaturation, if (darkTheme) DARK_INK_LIGHTNESS else LIGHT_INK_LIGHTNESS)
    val accent = tone(ACCENT_SATURATION, if (darkTheme) DARK_ACCENT_LIGHTNESS else LIGHT_ACCENT_LIGHTNESS)
    val muted = tone(MUTED_SATURATION, if (darkTheme) DARK_MUTED_LIGHTNESS else LIGHT_MUTED_LIGHTNESS)
    val outline = ground(if (darkTheme) DARK_OUTLINE_LIGHTNESS else LIGHT_OUTLINE_LIGHTNESS)

    return base.copy(
        // Headings and icons are drawn in the accent, so it is held to the text ratio.
        accent = ensureContrast(accent, surface, ContrastRequirement.TEXT),
        accentMuted = ensureContrast(muted, surface, ContrastRequirement.NON_TEXT),
        surface = surface,
        onSurface = ensureContrast(onSurface, surface, ContrastRequirement.TEXT),
        outline = ensureContrast(outline, surface, ContrastRequirement.NON_TEXT),
    )
}

// Zen "colourful": a dull picture's main colour near 0.2 saturation would stay grey.
private const val GROUND_TINT = 0.03f
private const val GROUND_MIX = 0.32f
private const val INK_MIX = 0.05f
private const val GROUND_FLOOR = 0.5f
private const val GROUND_CAP = 0.6f
private const val BROWN_MAX_LIGHTNESS = 0.45f
private const val BROWN_MAX_SATURATION = 0.07f

/** Zen's ground, `#2b2f34`. */
private const val DARK_SURFACE_LIGHTNESS = 0.186f
private const val LIGHT_SURFACE_LIGHTNESS = 0.94f

/** Zen's "soft" look: a gentle accent, stated outright so it reads the same on every picture. */
private const val ACCENT_SATURATION = 0.42f
private const val DARK_ACCENT_LIGHTNESS = 0.74f
private const val LIGHT_ACCENT_LIGHTNESS = 0.38f

private const val DARK_INK_LIGHTNESS = 0.92f
private const val LIGHT_INK_LIGHTNESS = 0.12f

private const val MUTED_SATURATION = 0.25f
private const val DARK_MUTED_LIGHTNESS = 0.74f
private const val LIGHT_MUTED_LIGHTNESS = 0.42f

private const val DARK_OUTLINE_LIGHTNESS = 0.58f
private const val LIGHT_OUTLINE_LIGHTNESS = 0.46f
