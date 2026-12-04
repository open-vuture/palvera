package com.openvuture.palvera.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

/** Bridges [Palette] (framework-free ints, unit tested) to what Compose wants. */

/** Colours with no Material 3 role, e.g. text on a photograph with no known background. */
@Immutable
data class WallpaperColors(
    val onWallpaper: Color,
    val scrim: Color,
    val wallpaperScrimAlpha: Float,
    /** Wallpaper colour derived against the scrimmed wallpaper, not a surface like `primary`. */
    val accent: Color,
    /** Estimated backdrop of free text, so non-wallpaper colours get the same contrast check. */
    val behindFreeText: Color,
    /** The wallpaper's strongest colours, strongest first, for the settings hero's colour band. */
    val swatches: List<Color> = emptyList(),
    /** Overlay veil colour, no alpha: dark scrim, or a hue-tinted light tone; see [veilAlpha]. */
    val veil: Color = scrim,
    val onVeil: Color = onWallpaper,
    /** The accent held to the text ratio on [veil]. */
    val veilAccent: Color = accent,
    val veilIsLight: Boolean = false,
    /** The wallpaper colours the accent is chosen from (primary, secondary, tertiary), for previews. */
    val accentSources: List<Int> = emptyList(),
    /** The accent the icons fall back to when none of [accentSources] has a hue. */
    val accentFallback: Int = 0,
    /** A plate lifted off [veil]: the light theme's counterpart to the dark theme's surface plate. */
    val veilLift: Color = veil,
    /** Second-rank text on the deck's dark ground, such as the unchosen of Static / Live. */
    val onGroundMuted: Color = lerp(scrim.copy(alpha = 1f), onWallpaper.copy(alpha = 1f), MUTED_INK),
) {
    /** Light veils never go under [LIGHT_VEIL_ALPHA]: over a dark picture they must carry dark ink. */
    fun veilAlpha(darkAlpha: Float): Float = if (veilIsLight) maxOf(darkAlpha, LIGHT_VEIL_ALPHA) else darkAlpha
}

private const val LIGHT_VEIL_ALPHA = 0.74f

/** Measured 7.5:1 on the deck ground (#9e9e9e on #060505): clearly second to full ink, far above 4.5:1. */
private const val MUTED_INK = 0.7f

val LocalIconPalette = staticCompositionLocalOf { Palette.FallbackDark.iconPalette() }

val LocalWallpaperColors = staticCompositionLocalOf {
    WallpaperColors(
        onWallpaper = Color.White,
        scrim = Color.Black,
        wallpaperScrimAlpha = scrimAlphaFor(WallpaperBrightness.Mixed),
        accent = Color(wallpaperAccent(Palette.FallbackDark, WallpaperBrightness.Mixed)),
        behindFreeText = Color(
            scrimmedWallpaper(Palette.FallbackDark, WallpaperBrightness.Mixed),
        ),
    )
}

/** Full M3 scheme from eight tokens; every foreground contrast-guarded, background transparent. */
fun Palette.toColorScheme(isDark: Boolean): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()

    val surfaceColor = Color(surface)
    val onSurfaceColor = Color(onSurface)
    val accentColor = Color(accent)
    val mutedColor = Color(accentMuted)
    val errorColor = Color(error)

    // Ink is checked against every plate it sits on, not just the plain surface.
    val plates = listOf(
        surface,
        surfaceColor.raised(onSurfaceColor, RAISE_HIGHEST).toArgb(),
        accentColor.copy(alpha = CONTAINER_ALPHA).compositeOver(surfaceColor).toArgb(),
        mutedColor.copy(alpha = CONTAINER_ALPHA).compositeOver(surfaceColor).toArgb(),
    )
    val ink = readableOnAll(onSurface, plates)

    return base.copy(
        primary = accentColor,
        onPrimary = Color(onAccent),
        primaryContainer = accentColor.copy(alpha = CONTAINER_ALPHA),
        onPrimaryContainer = ink,

        secondary = mutedColor,
        onSecondary = Color(bestForegroundOn(accentMuted)),
        secondaryContainer = mutedColor.copy(alpha = CONTAINER_ALPHA),
        onSecondaryContainer = ink,

        tertiary = mutedColor,
        onTertiary = Color(bestForegroundOn(accentMuted)),

        surface = surfaceColor,
        onSurface = ink,
        surfaceVariant = surfaceColor,
        onSurfaceVariant = ink,

        // Fill the container roles, or cards and dialogs fall back to Material's stock purple.
        surfaceContainerLowest = surfaceColor,
        surfaceContainerLow = surfaceColor.raised(onSurfaceColor, RAISE_LOW),
        surfaceContainer = surfaceColor.raised(onSurfaceColor, RAISE_MEDIUM),
        surfaceContainerHigh = surfaceColor.raised(onSurfaceColor, RAISE_HIGH),
        surfaceContainerHighest = surfaceColor.raised(onSurfaceColor, RAISE_HIGHEST),

        // The wallpaper is the background. Anything opaque here hides it.
        background = Color.Transparent,
        onBackground = Color(onWallpaper),

        outline = Color(outline),
        outlineVariant = Color(outline).copy(alpha = OUTLINE_VARIANT_ALPHA),
        scrim = Color(scrim),

        error = readable(error, surface, forText = true),
        onError = Color(onError),
        errorContainer = errorColor.copy(alpha = CONTAINER_ALPHA),
        onErrorContainer = readable(error, surface, forText = true),
    )
}

/** Contrast guard for a scheme role: the last point an unreadable pairing can be caught. */
private fun readable(foreground: Int, background: Int, forText: Boolean = true): Color {
    val required = if (forText) ContrastRequirement.TEXT else ContrastRequirement.NON_TEXT
    return Color(ensureContrast(foreground, background, required))
}

/** [foreground] adjusted to pass on all [backgrounds]; else black or white, best on the worst. */
internal fun readableOnAll(foreground: Int, backgrounds: List<Int>): Color {
    var ink = foreground
    repeat(backgrounds.size) {
        val failing = backgrounds.firstOrNull { contrastRatio(ink, it) < ContrastRequirement.TEXT } ?: return Color(ink)
        ink = ensureContrast(ink, failing, ContrastRequirement.TEXT)
    }
    if (backgrounds.all { contrastRatio(ink, it) >= ContrastRequirement.TEXT }) return Color(ink)
    return Color(listOf(BLACK, WHITE).maxBy { end -> backgrounds.minOf { contrastRatio(end, it) } })
}

private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/** Surface lifted towards its foreground, which separates tones in dark and light palettes. */
private fun Color.raised(foreground: Color, amount: Float): Color =
    foreground.copy(alpha = amount).compositeOver(this)

private const val RAISE_LOW = 0.03f
private const val RAISE_MEDIUM = 0.05f
private const val RAISE_HIGH = 0.08f
private const val RAISE_HIGHEST = 0.11f

/** Containers are the same hue at reduced strength, so they read as a tint, not a second colour. */
private const val CONTAINER_ALPHA = 0.22f

/** Dividers are quieter than borders around a whole surface. */
private const val OUTLINE_VARIANT_ALPHA = 0.5f

/** Reads a live Material You scheme back into the eight tokens, so both paths share one pipeline. */
fun ColorScheme.toPalette(): Palette = Palette(
    accent = primary.toArgb(),
    accentMuted = secondary.toArgb(),
    surface = surface.toArgb(),
    onSurface = onSurface.toArgb(),
    onWallpaper = Color.White.toArgb(),
    scrim = scrim.toArgb(),
    outline = outline.toArgb(),
    error = error.toArgb(),
)

/** Fixed near-white and near-black ends for widget parts, independent of the palette. */
object InkEnds {
    val light = Color(0xFFF7F3F0)
    val dark = Color(0xFF141112)
}
