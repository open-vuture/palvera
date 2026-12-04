package com.openvuture.palvera.ui.settings

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.openvuture.palvera.ui.theme.ContrastRequirement
import com.openvuture.palvera.ui.theme.Hsl
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.argbToHsl
import com.openvuture.palvera.ui.theme.bestForegroundOn
import com.openvuture.palvera.ui.theme.ensureContrast
import com.openvuture.palvera.ui.theme.hslToArgb

/** Dark tiles stay near-grey charcoal whatever the wallpaper; only the accent keeps its hue. */
@Composable
fun SettingsColors(alwaysDark: Boolean = false, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    // A surface that always stands on a black veil (the tour) keeps the charcoal in the light theme too.
    val light = Palvera.wallpaper.veilIsLight && !alwaysDark
    val scheme = remember(base, light) { settingsScheme(base, if (light) LightTones else DarkTones) }
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) { content() }
    }
}

/** Dark: calm charcoal. Light: pale accent-tinted tiles, deeper well, near-white lift, dark ink. */
private class SettingsTones(
    val tileSaturation: Float,
    val inkSaturation: Float,
    val tile: Float,
    val well: Float,
    val raised: Float,
    val ink: Float,
    val muted: Float,
)

private val DarkTones = SettingsTones(
    tileSaturation = 0.06f, inkSaturation = 0.08f,
    tile = 0.17f, well = 0.12f, raised = 0.23f, ink = 0.93f, muted = 0.72f,
)

private val LightTones = SettingsTones(
    tileSaturation = 0.30f, inkSaturation = 0.10f,
    tile = 0.94f, well = 0.85f, raised = 0.98f, ink = 0.12f, muted = 0.36f,
)

private fun settingsScheme(base: ColorScheme, tones: SettingsTones): ColorScheme {
    // A trace of the accent's hue keeps the grey from reading cold or blue; no more than that.
    val hue = argbToHsl(base.primary.toArgb()).hue
    fun tone(lightness: Float, saturation: Float = tones.tileSaturation) = Color(hslToArgb(Hsl(hue, saturation, lightness)))

    val tile = tone(tones.tile)
    val well = tone(tones.well)
    val raised = tone(tones.raised)
    val ink = tone(tones.ink, tones.inkSaturation)
    val muted = Color(ensureContrast(tone(tones.muted).toArgb(), tile.toArgb(), ContrastRequirement.TEXT))
    val accent = Color(ensureContrast(base.primary.toArgb(), tile.toArgb(), ContrastRequirement.NON_TEXT))
    val onAccent = Color(bestForegroundOn(accent.toArgb()))

    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accent,
        onPrimaryContainer = onAccent,
        surface = well,
        onSurface = ink,
        onSurfaceVariant = muted,
        surfaceContainer = tile,
        surfaceContainerHigh = tile,
        surfaceContainerHighest = raised,
        surfaceVariant = raised,
        outline = muted,
    )
}

