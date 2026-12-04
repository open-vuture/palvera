package com.openvuture.palvera.ui.theme

/** Eight ARGB ints; the full ColorScheme and on-colours are derived, and ints keep it unit testable. */
data class Palette(
    /** Primary action, selection, active state. */
    val accent: Int,
    /** Secondary emphasis, chips, inactive selection. */
    val accentMuted: Int,
    /** Tinted panels: search field, cards, folder sheets. */
    val surface: Int,
    /** Text and icons on a surface. */
    val onSurface: Int,
    /** Text and icons standing free on the wallpaper: app names, clock. */
    val onWallpaper: Int,
    /** The 1dp border, dividers. */
    val outline: Int,
    /** Dimming behind sheets and behind free-standing text. */
    val scrim: Int,
    /** Destructive actions, failure states. */
    val error: Int,
) {
    val onAccent: Int get() = bestForegroundOn(accent)
    val onError: Int get() = bestForegroundOn(error)

    companion object {
        /** Low-chroma fallback below Android 12 or with dynamic colour off; ratios in docs/style-guide.md. */
        val FallbackLight = Palette(
            // Grey: the fallback has no picture to borrow a hue from, so it takes none.
            accent = 0xFF3A3B3D.toInt(),
            accentMuted = 0xFF5E6064.toInt(),
            surface = 0xFFF4F5F8.toInt(),
            onSurface = 0xFF1A1C1F.toInt(),
            onWallpaper = 0xFFFFFFFF.toInt(),
            outline = 0xFF74777F.toInt(),
            scrim = 0xFF000000.toInt(),
            error = 0xFFBA1A1A.toInt(),
        )

        val FallbackDark = Palette(
            accent = 0xFFD4D5D7.toInt(),
            accentMuted = 0xFFB4B6BA.toInt(),
            surface = 0xFF1A1C1F.toInt(),
            onSurface = 0xFFE3E5E9.toInt(),
            onWallpaper = 0xFFFFFFFF.toInt(),
            outline = 0xFF8E9199.toInt(),
            scrim = 0xFF000000.toInt(),
            error = 0xFFFFB4AB.toInt(),
        )
    }
}

/** One pair that failed the contrast guard, named so the user can see what to change. */
data class ContrastViolation(
    val foreground: String,
    val background: String,
    val required: Double,
    val actual: Double,
)

/** Every pair the guard checks; onWallpaper is absent, it is handled by [scrimAlphaFor]. */
fun validatePalette(palette: Palette): List<ContrastViolation> {
    val pairs = listOf(
        Triple("onSurface", palette.onSurface to palette.surface, ContrastRequirement.TEXT),
        Triple("accent", palette.accent to palette.surface, ContrastRequirement.NON_TEXT),
        Triple("accentMuted", palette.accentMuted to palette.surface, ContrastRequirement.NON_TEXT),
        Triple("outline", palette.outline to palette.surface, ContrastRequirement.NON_TEXT),
        Triple("error", palette.error to palette.surface, ContrastRequirement.TEXT),
        Triple("onAccent", palette.onAccent to palette.accent, ContrastRequirement.TEXT),
        Triple("onError", palette.onError to palette.error, ContrastRequirement.TEXT),
    )

    return pairs.mapNotNull { (name, colors, required) ->
        val (foreground, background) = colors
        val actual = contrastRatio(foreground, background)
        if (actual >= required) {
            null
        } else {
            ContrastViolation(
                foreground = name,
                background = if (name == "onAccent") "accent" else if (name == "onError") "error" else "surface",
                required = required,
                actual = actual,
            )
        }
    }
}

/** Dim behind free text, keyed off the system's wallpaper summary and erring dark; values unverified. */
fun scrimAlphaFor(wallpaperBrightness: WallpaperBrightness): Float = when (wallpaperBrightness) {
    WallpaperBrightness.Bright -> 0.45f
    WallpaperBrightness.Mixed -> 0.35f
    WallpaperBrightness.Dark -> 0.25f
}

/** Halo darkness at the glyph; one number shared by WallpaperText and the accent contrast maths. */
const val HALO_ALPHA = 0.65f

enum class WallpaperBrightness {
    Bright,

    /** Genuinely mixed, or the platform would not say. Gets the middle scrim. */
    Mixed,

    Dark,
}

/** Brightness band of the dominant colour, asymmetric towards darker scrims; null means unreported. */
fun wallpaperBrightnessOf(dominantColorArgb: Int?): WallpaperBrightness {
    if (dominantColorArgb == null) return WallpaperBrightness.Mixed

    val luminance = relativeLuminance(dominantColorArgb)
    return when {
        luminance > BRIGHT_ABOVE -> WallpaperBrightness.Bright
        luminance < DARK_BELOW -> WallpaperBrightness.Dark
        else -> WallpaperBrightness.Mixed
    }
}

private const val BRIGHT_ABOVE = 0.5
private const val DARK_BELOW = 0.15
