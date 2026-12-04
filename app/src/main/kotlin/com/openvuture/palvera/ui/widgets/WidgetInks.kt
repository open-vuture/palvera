package com.openvuture.palvera.ui.widgets

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.openvuture.palvera.data.WidgetInk
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.data.WidgetPart
import com.openvuture.palvera.ui.theme.ContrastRequirement
import com.openvuture.palvera.ui.theme.InkEnds
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.ensureContrast

/** The look of the widget being drawn, handed down by `NativeWidgetContent`. */
val LocalWidgetLook = staticCompositionLocalOf { WidgetLook() }

/** Ink for [part] from the wallpaper's tokens; a part's background is the user's colour, not a plate. */
@Composable
fun inkOf(part: WidgetPart): Color = inkColor(LocalWidgetLook.current.inkOf(part))

@Composable
fun inkColor(ink: WidgetInk): Color {
    val colors = MaterialTheme.colorScheme
    val wallpaper = Palvera.wallpaper
    return when (ink) {
        WidgetInk.Text -> wallpaper.onWallpaper
        WidgetInk.Accent -> wallpaper.accent
        // The muted accent, held to the text ratio against the wallpaper.
        WidgetInk.Soft -> Color(ensureContrast(colors.secondary.toArgb(), wallpaper.behindFreeText.toArgb(), ContrastRequirement.TEXT))
        WidgetInk.Light -> InkEnds.light
        WidgetInk.Dark -> InkEnds.dark
    }
}
