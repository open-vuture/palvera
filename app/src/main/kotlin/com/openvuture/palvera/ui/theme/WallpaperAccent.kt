package com.openvuture.palvera.ui.theme

/** Accent for content standing free on the wallpaper; pure ARGB ints, unit tested on the JVM. */

/** Most saturated wallpaper colour (platform ranks by area); palette accent when none is usable. */
internal fun wallpaperAccentSource(
    palette: Palette,
    wallpaperPrimary: Int? = null,
    wallpaperSecondary: Int? = null,
    wallpaperTertiary: Int? = null,
): Int = mostColourful(wallpaperPrimary, wallpaperSecondary, wallpaperTertiary) ?: palette.accent

/** Estimated backdrop of free content at halo strength: dominant colour, or the band's tone. */
fun scrimmedWallpaper(
    palette: Palette,
    brightness: WallpaperBrightness,
    wallpaperDominant: Int? = null,
): Int = blendOver(
    foreground = palette.scrim,
    background = wallpaperDominant ?: assumedToneFor(brightness),
    strength = HALO_ALPHA,
)

/** Wallpaper hue at a readable lightness, held to the 4.5:1 text ratio by the contrast guard. */
fun wallpaperAccent(
    palette: Palette,
    brightness: WallpaperBrightness,
    wallpaperPrimary: Int? = null,
    wallpaperSecondary: Int? = null,
    wallpaperTertiary: Int? = null,
    saturationScale: Float = 1f,
): Int {
    val background = scrimmedWallpaper(palette, brightness, wallpaperPrimary)
    val source = wallpaperAccentSource(
        palette = palette,
        wallpaperPrimary = wallpaperPrimary,
        wallpaperSecondary = wallpaperSecondary,
        wallpaperTertiary = wallpaperTertiary,
    )

    return accentAgainst(source, background, saturationScale)
}

/** [wallpaperAccent]'s normalisation for a colour from elsewhere (album art). */
fun accentAgainst(source: Int, background: Int, saturationScale: Float = 1f): Int {
    val accent = accentOf(
        source = source,
        onDarkPlate = relativeLuminance(background) < DARK_BACKGROUND_LUMINANCE,
        saturationScale = saturationScale,
    )
    return ensureContrast(accent, background, ContrastRequirement.TEXT)
}

/** Assumed tone when the platform reports no colour; errs to the middle, the guard decides. */
private fun assumedToneFor(brightness: WallpaperBrightness): Int = when (brightness) {
    WallpaperBrightness.Bright -> 0xFFE8E8E8.toInt()
    WallpaperBrightness.Mixed -> 0xFF808080.toInt()
    WallpaperBrightness.Dark -> 0xFF1A1A1A.toInt()
}

/** Below this the scrimmed wallpaper counts as dark and wants the lighter accent. */
private const val DARK_BACKGROUND_LUMINANCE = 0.18
