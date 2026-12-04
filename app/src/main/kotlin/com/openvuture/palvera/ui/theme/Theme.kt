package com.openvuture.palvera.ui.theme

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.openvuture.palvera.data.ColorSource
import com.openvuture.palvera.data.DefaultFonts
import com.openvuture.palvera.data.FontChoice
import com.openvuture.palvera.data.ThemeMode
import com.openvuture.palvera.data.WallpaperColourStrength
import com.openvuture.palvera.launcher.UploadedFont
import com.openvuture.palvera.launcher.WallpaperTones

/** Applies docs/style-guide.md; every colour source passes the same contrast guard. */
@Composable
fun PalveraTheme(
    themeMode: ThemeMode = ThemeMode.FollowSystem,
    colorSource: ColorSource = ColorSource.Wallpaper,
    /** The accent "Own" is built around; only read when [colorSource] is [ColorSource.Custom]. */
    customAccent: Int? = null,
    /** How strongly the wallpaper's colour is worn; only read when [colorSource] is [ColorSource.Wallpaper]. */
    wallpaperStrength: WallpaperColourStrength = WallpaperColourStrength.Strong,
    wallpaperBrightness: WallpaperBrightness = WallpaperBrightness.Mixed,
    wallpaperTones: WallpaperTones = WallpaperTones(),
    headingFont: FontChoice = DefaultFonts.heading,
    bodyFont: FontChoice = DefaultFonts.text,
    uploadedFonts: List<UploadedFont> = emptyList(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        ThemeMode.FollowSystem -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

    // wallpaperTones keyed in: the Material You context does not change with the wallpaper.
    val basePalette = remember(colorSource, customAccent, darkTheme, context, wallpaperTones) {
        resolvePalette(context, darkTheme, colorSource, customAccent, wallpaperTones)
    }
    // Shares come from the picture or the Own colour; the text scrim reads the real picture.
    val paletteTones = remember(colorSource, customAccent, wallpaperTones) {
        if (colorSource == ColorSource.Custom && customAccent != null) ownColourTones(customAccent) else wallpaperTones
    }
    // From the wallpaper at the chosen strength, or exactly the colour the user picked.
    val iconPalette = remember(basePalette, wallpaperTones, colorSource, customAccent, wallpaperStrength) {
        when (colorSource) {
            ColorSource.Wallpaper -> iconPalette(
                palette = basePalette,
                wallpaperPrimary = wallpaperTones.primary,
                wallpaperSecondary = wallpaperTones.secondary,
                wallpaperTertiary = wallpaperTones.tertiary,
                saturationScale = wallpaperStrength.saturationScale,
            )
            ColorSource.Custom -> customAccent?.let { ownIconPalette(basePalette, it) } ?: basePalette.iconPalette()
        }
    }
    // One accent for settings, headings, icons and the menu button alike.
    val palette = remember(basePalette, iconPalette) { basePalette.withAccentOf(iconPalette) }
    val colorScheme = remember(palette, darkTheme) { palette.toColorScheme(darkTheme) }

    val wallpaperColors = remember(palette, basePalette, colorScheme, wallpaperBrightness, wallpaperTones, paletteTones, colorSource, darkTheme, wallpaperStrength) {
        WallpaperColors(
            onWallpaper = Color(palette.onWallpaper),
            scrim = colorScheme.scrim,
            wallpaperScrimAlpha = scrimAlphaFor(wallpaperBrightness),
            // Clock and widgets follow the chosen source's accent, including Own.
            accent = Color(
                if (colorSource == ColorSource.Wallpaper) {
                    // The base palette: its accent already carries icon strength; avoids double scaling.
                    wallpaperAccent(
                        palette = basePalette,
                        brightness = wallpaperBrightness,
                        saturationScale = wallpaperStrength.saturationScale,
                        wallpaperPrimary = wallpaperTones.primary,
                        wallpaperSecondary = wallpaperTones.secondary,
                        wallpaperTertiary = wallpaperTones.tertiary,
                    )
                } else {
                    accentAgainst(palette.accent, scrimmedWallpaper(palette, wallpaperBrightness, wallpaperTones.primary))
                },
            ),
            behindFreeText = Color(
                scrimmedWallpaper(palette, wallpaperBrightness, wallpaperTones.primary),
            ),
            // Measured on Palvera's own wallpaper; a foreign one only hands out its three tones.
            swatches = paletteTones.swatches.ifEmpty { paletteTones.all }.map { Color(it) },
            accentSources = listOfNotNull(paletteTones.primary, paletteTones.secondary, paletteTones.tertiary),
            accentFallback = basePalette.accent,
        ).let { colours -> if (darkTheme) colours else colours.withLightVeil(palette.accent) }
    }

    val typography = remember(headingFont, bodyFont, uploadedFonts) {
        typographyOf(
            heading = resolveFamily(headingFont, uploadedFonts),
            body = resolveFamily(bodyFont, uploadedFonts),
        )
    }

    CompositionLocalProvider(
        LocalSpacing provides Spacing(),
        LocalUploadedFonts provides uploadedFonts,
        LocalWallpaperColors provides wallpaperColors,
        LocalIconPalette provides iconPalette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = PalveraShapes,
            typography = typography,
            content = content,
        )
    }
}

/** Custom carries the picked accent's hue into every accent tone via the guard. */
private fun resolvePalette(
    context: Context,
    darkTheme: Boolean,
    source: ColorSource,
    customAccent: Int?,
    wallpaperTones: WallpaperTones,
): Palette = when (source) {
    // Surfaces and inks carry shares of the own colour, as they would of a picture's main colour.
    ColorSource.Custom -> customAccent
        ?.let { accent -> (wallpaperPalette(ownColourTones(accent), darkTheme) ?: shippedPalette(darkTheme)).copy(accent = accent) }
        ?: shippedPalette(darkTheme)
    ColorSource.Wallpaper -> wallpaperPalette(wallpaperTones, darkTheme)
        // A grey picture gets greys; Material You's tertiary always carries a hue.
        ?: if (wallpaperTones.hasOnlyGreys()) {
            shippedPalette(darkTheme)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicPalette(context, darkTheme)
        } else {
            shippedPalette(darkTheme)
        }
}

private fun WallpaperTones.hasOnlyGreys(): Boolean {
    val tones = listOfNotNull(primary, secondary, tertiary)
    return tones.isNotEmpty() && mostColourful(*tones.toTypedArray()) == null
}

private fun shippedPalette(darkTheme: Boolean): Palette =
    if (darkTheme) Palette.FallbackDark else Palette.FallbackLight

/** Material You through the contrast guard; accent from tertiary so it stands off the picture. */
@RequiresApi(Build.VERSION_CODES.S)
private fun dynamicPalette(context: Context, darkTheme: Boolean): Palette {
    val scheme = if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }
    return scheme.toPalette().copy(accent = scheme.tertiary.toArgb())
}

/** The light theme's overlay veil: a pale tone of the accent's hue, dark ink and a deep accent on it. */
private fun WallpaperColors.withLightVeil(accentArgb: Int): WallpaperColors {
    val hue = argbToHsl(accentArgb).hue
    val veil = hslToArgb(Hsl(hue, LIGHT_VEIL_SATURATION, LIGHT_VEIL_LIGHTNESS))
    val ink = ensureContrast(hslToArgb(Hsl(hue, LIGHT_INK_SATURATION, LIGHT_INK_LIGHTNESS)), veil, ContrastRequirement.TEXT)
    return copy(
        veil = Color(veil),
        onVeil = Color(ink),
        // Held against the veil at its thinnest over a black picture, the darkest it ever gets.
        veilAccent = Color(ensureContrast(accentArgb, blendOver(veil, BLACK, LIGHT_VEIL_FLOOR), ContrastRequirement.TEXT)),
        veilIsLight = true,
        veilLift = Color(hslToArgb(Hsl(hue, LIGHT_VEIL_SATURATION, LIGHT_LIFT_LIGHTNESS))),
    )
}

private const val LIGHT_VEIL_SATURATION = 0.35f
private const val LIGHT_VEIL_FLOOR = 0.74f
private const val LIGHT_LIFT_LIGHTNESS = 0.98f
private const val BLACK = 0xFF000000.toInt()
private const val LIGHT_VEIL_LIGHTNESS = 0.90f
private const val LIGHT_INK_SATURATION = 0.10f
private const val LIGHT_INK_LIGHTNESS = 0.12f

/** Shorthand so composables read `Palvera.space.lg` instead of reaching for the local. */
object Palvera {
    val space: Spacing
        @Composable get() = LocalSpacing.current

    val wallpaper: WallpaperColors
        @Composable get() = LocalWallpaperColors.current

    val icons: IconPalette
        @Composable get() = LocalIconPalette.current
}
