package com.openvuture.palvera.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import com.openvuture.palvera.ui.theme.HALO_ALPHA
import com.openvuture.palvera.ui.theme.Palvera

/** Readable text on the wallpaper via a glyph shadow, not a scrim plate behind it. */
@Composable
fun TextStyle.onWallpaper(enabled: Boolean = true, ink: Color? = null): TextStyle {
    if (!enabled) return this

    return copy(shadow = wallpaperHalo(fontSize, ink))
}

/** The halo [onWallpaper] draws, for a span that sets its own colour inside a styled line. */
@Composable
fun wallpaperHalo(fontSize: TextUnit, ink: Color? = null): Shadow {
    // Dark ink a widget part was set to gets a light halo: a dark one would only thicken it.
    val haloColor = if (ink != null && ink.luminance() < DARK_INK) Color.White else Palvera.wallpaper.scrim
    return Shadow(
        color = haloColor.copy(alpha = HALO_ALPHA),
        offset = Offset.Zero,
        blurRadius = fontSize.value.coerceAtLeast(MINIMUM_BLUR_BASE) * BLUR_SHARE,
    )
}

/** The halo scales with the type, so a clock and an app name look like the same treatment. */
internal const val BLUR_SHARE = 0.22f

/** Below this relative luminance an ink counts as dark and takes a light halo. */
private const val DARK_INK = 0.25f

/** A blur below a couple of pixels is not a halo, it is a smudge on the edge. */
private const val MINIMUM_BLUR_BASE = 12f
