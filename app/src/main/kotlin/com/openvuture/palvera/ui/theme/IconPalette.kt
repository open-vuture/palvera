package com.openvuture.palvera.ui.theme

import com.openvuture.palvera.data.IconStyleChoice
import com.openvuture.palvera.launcher.IconColors

/** Plate and glyph colours per look; never a pale tint of the surface, which read as smoked glass. */
data class IconPalette(
    /** The wallpaper accent at full strength: Solid's plate. */
    val accent: Int,
    /** Dark ink of the accent's hue, checked against [accent]: Solid's glyph. */
    val accentInk: Int,
    /** The accent held against the surface behind a plate-less icon: Bare's glyph. */
    val bareSymbol: Int,
    /** The accent held against black: Inverted black's glyph. */
    val onBlackSymbol: Int,
    /** A deep accent held against white: Inverted white's glyph. */
    val onWhiteSymbol: Int,
    /** Quieter than the themed plate: a backing for someone else's colours. */
    val legacyPlate: Int,
) {
    /** A transparent plate means none. */
    fun themed(style: IconStyleChoice): ThemedColors = when (style) {
        IconStyleChoice.Solid -> ThemedColors(plate = accent, symbol = accentInk)
        IconStyleChoice.Bare -> ThemedColors(plate = TRANSPARENT, symbol = bareSymbol)
        IconStyleChoice.InvertedBlack -> ThemedColors(plate = BLACK, symbol = onBlackSymbol)
        IconStyleChoice.InvertedWhite -> ThemedColors(plate = WHITE, symbol = onWhiteSymbol)
    }
}

data class ThemedColors(val plate: Int, val symbol: Int)

fun IconPalette.iconColors(style: IconStyleChoice): IconColors {
    val themed = themed(style)
    return IconColors(themedTint = themed.symbol, themedBackground = themed.plate, plate = legacyPlate)
}

/** Borrows one wallpaper hue, sets saturation and lightness per look, glyphs at non-text contrast. */
fun iconPalette(
    palette: Palette,
    wallpaperPrimary: Int? = null,
    wallpaperSecondary: Int? = null,
    wallpaperTertiary: Int? = null,
    /** [com.openvuture.palvera.data.WallpaperColourStrength]: 1 is full strength. */
    saturationScale: Float = 1f,
): IconPalette {
    val source = wallpaperAccentSource(
        palette = palette,
        wallpaperPrimary = wallpaperPrimary,
        wallpaperSecondary = wallpaperSecondary,
        wallpaperTertiary = wallpaperTertiary,
    )
    val hue = argbToHsl(source).hue
    // No hue anywhere: greys, never an invented hue; a saturation floor would turn grey into red.
    val hasHue = argbToHsl(source).saturation >= MIN_USABLE_SATURATION
    val saturation = if (hasHue) argbToHsl(source).saturation.coerceAtLeast(MIN_ACCENT_SATURATION) else 0f
    fun tone(lightness: Float, minSaturation: Float = saturation) =
        hslToArgb(Hsl(hue, if (hasHue) saturation.coerceAtLeast(minSaturation) * saturationScale else 0f, lightness))

    val surfaceIsDark = relativeLuminance(palette.surface) < DARK_PLATE_LUMINANCE
    // Light theme Solid: deep accent plate with a light glyph; a bright plate vanished on light tiles.
    val ink = if (surfaceIsDark) Hsl(hue, INK_SATURATION, INK_LIGHTNESS) else Hsl(hue, LIGHT_INK_SATURATION, LIGHT_INK_LIGHTNESS)
    val accent = if (surfaceIsDark) {
        tone(SOLID_PLATE_LIGHTNESS, SOLID_PLATE_SATURATION)
    } else {
        // Deep enough for the light glyph: yellow at a blue's lightness is still bright.
        var lightness = LIGHT_SOLID_PLATE_LIGHTNESS
        while (lightness > MIN_LIGHT_SOLID_PLATE_LIGHTNESS &&
            contrastRatio(hslToArgb(ink), tone(lightness, SOLID_PLATE_SATURATION)) < LIGHT_GLYPH_RATIO
        ) {
            lightness -= PLATE_LIGHTNESS_STEP
        }
        tone(lightness, SOLID_PLATE_SATURATION)
    }

    return IconPalette(
        accent = accent,
        accentInk = ensureContrast(hslToArgb(ink), accent, ContrastRequirement.NON_TEXT),
        bareSymbol = ensureContrast(accentOf(source, onDarkPlate = surfaceIsDark, saturationScale), palette.surface, ContrastRequirement.NON_TEXT),
        onBlackSymbol = ensureContrast(tone(ON_BLACK_LIGHTNESS), BLACK, ContrastRequirement.NON_TEXT),
        onWhiteSymbol = ensureContrast(tone(ON_WHITE_LIGHTNESS), WHITE, ContrastRequirement.NON_TEXT),
        legacyPlate = blendOver(palette.accentMuted, palette.surface, LEGACY_PLATE_STRENGTH),
    )
}

/** One accent everywhere (the icon plate's), held to text contrast since headings use it. */
fun Palette.withAccentOf(icons: IconPalette): Palette {
    val accentHsl = argbToHsl(icons.accent)
    val muted = argbToHsl(accentMuted)
    // Muted saturation comes from the accent: the grey fallback has none and would drop the hue.
    return copy(
        accent = ensureContrast(icons.accent, surface, ContrastRequirement.TEXT),
        accentMuted = ensureContrast(hslToArgb(Hsl(accentHsl.hue, accentHsl.saturation * MUTED_SATURATION_SHARE, muted.lightness)), surface, ContrastRequirement.NON_TEXT),
    )
}

/** The icon colours with nothing known about the wallpaper. */
fun Palette.iconPalette(): IconPalette = iconPalette(palette = this)

/** "Own" colour: Solid's plate is the pick exactly; glyphs still pass the contrast guard. */
fun ownIconPalette(palette: Palette, picked: Int): IconPalette {
    // Exact unless it vanishes into the surface; then only lightness moves to the non-text ratio.
    val plate = ensureContrast(picked, palette.surface, ContrastRequirement.NON_TEXT)
    return IconPalette(
        accent = plate,
        accentInk = bestForegroundOn(plate),
        bareSymbol = ensureContrast(picked, palette.surface, ContrastRequirement.NON_TEXT),
        onBlackSymbol = ensureContrast(picked, BLACK, ContrastRequirement.NON_TEXT),
        onWhiteSymbol = ensureContrast(picked, WHITE, ContrastRequirement.NON_TEXT),
        legacyPlate = blendOver(picked, palette.surface, LEGACY_PLATE_STRENGTH),
    )
}

/** Most saturated reported colour, skipping greys and near-black/white whose hue is noise. */
internal fun mostColourful(vararg colors: Int?): Int? = colors
    .filterNotNull()
    .filter { color ->
        val hsl = argbToHsl(color)
        hsl.saturation >= MIN_USABLE_SATURATION &&
            hsl.lightness in MIN_USABLE_LIGHTNESS..MAX_USABLE_LIGHTNESS
    }
    .maxByOrNull { argbToHsl(it).saturation }

/** Wallpaper hue with a saturation floor and readable lightness; raw colours can be near-black. */
internal fun accentOf(source: Int, onDarkPlate: Boolean, saturationScale: Float = 1f): Int {
    val hsl = argbToHsl(source)
    val hasHue = hsl.saturation >= MIN_USABLE_SATURATION
    return hslToArgb(
        hsl.copy(
            saturation = if (hasHue) hsl.saturation.coerceAtLeast(MIN_ACCENT_SATURATION) * saturationScale else 0f,
            lightness = if (onDarkPlate) ACCENT_LIGHTNESS_ON_DARK else ACCENT_LIGHTNESS_ON_LIGHT,
        ),
    )
}

/** [foreground] at [strength] over an opaque [background], as an opaque colour. */
internal fun blendOver(foreground: Int, background: Int, strength: Float): Int {
    val amount = strength.coerceIn(0f, 1f)
    fun channel(shift: Int): Int {
        val front = (foreground shr shift) and 0xFF
        val back = (background shr shift) and 0xFF
        return (back + (front - back) * amount).toInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

/** The legacy plate is a backing for someone else's artwork, so it stays quieter still. */
private const val LEGACY_PLATE_STRENGTH = 0.12f

/** How much of the accent's saturation the muted accent keeps. */
private const val MUTED_SATURATION_SHARE = 0.45f

/** Below this a colour is a grey and has no hue worth borrowing. */
private const val MIN_USABLE_SATURATION = 0.12f
private const val MIN_USABLE_LIGHTNESS = 0.06f
private const val MAX_USABLE_LIGHTNESS = 0.94f

/** An accent is saturated. A washed-out wallpaper still gets icons that read as coloured. */
private const val MIN_ACCENT_SATURATION = 0.55f

/** Bright enough to carry the hue on a dark plate, dark enough to carry it on a light one. */
private const val ACCENT_LIGHTNESS_ON_DARK = 0.62f
private const val ACCENT_LIGHTNESS_ON_LIGHT = 0.38f

/** Solid's plate: the accent as a colour of its own, bright enough to carry dark ink. */
private const val SOLID_PLATE_LIGHTNESS = 0.64f
private const val SOLID_PLATE_SATURATION = 0.72f
private const val INK_SATURATION = 0.45f
private const val INK_LIGHTNESS = 0.12f
private const val LIGHT_SOLID_PLATE_LIGHTNESS = 0.40f
private const val MIN_LIGHT_SOLID_PLATE_LIGHTNESS = 0.24f
private const val PLATE_LIGHTNESS_STEP = 0.02f
private const val LIGHT_GLYPH_RATIO = 4.0
private const val LIGHT_INK_SATURATION = 0.40f
private const val LIGHT_INK_LIGHTNESS = 0.93f
private const val ON_BLACK_LIGHTNESS = 0.62f
private const val ON_WHITE_LIGHTNESS = 0.44f

private const val TRANSPARENT = 0x00000000
private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/** Below this the plate counts as dark and wants a light symbol. */
private const val DARK_PLATE_LUMINANCE = 0.18

/** Solid's plate and glyph for the strength picker previews, same derivation as the icons. */
fun solidPreview(swatches: List<Int>, fallbackAccent: Int, saturationScale: Float, darkTheme: Boolean): ThemedColors =
    iconPalette(
        palette = (if (darkTheme) Palette.FallbackDark else Palette.FallbackLight).copy(accent = fallbackAccent),
        wallpaperPrimary = swatches.getOrNull(0),
        wallpaperSecondary = swatches.getOrNull(1),
        wallpaperTertiary = swatches.getOrNull(2),
        saturationScale = saturationScale,
    ).themed(IconStyleChoice.Solid)
