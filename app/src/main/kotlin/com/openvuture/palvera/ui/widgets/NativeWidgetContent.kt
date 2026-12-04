package com.openvuture.palvera.ui.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetFonts
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.data.WidgetSettings

/** Exhaustive `when`: a new [NativeWidget] fails to compile until it draws something. */
@Composable
fun NativeWidgetContent(
    widget: NativeWidget,
    /** Its face, fonts and colours; every placed native widget carries its own. */
    look: WidgetLook,
    editing: Boolean,
    imageScale: Float,
    modifier: Modifier = Modifier,
) {
    val settings = LocalWidgetSettings.current

    val perform = LocalWidgetAction.current
    // While editing a tap opens the widget's options, or it could never be configured.
    fun actionOf(binding: GestureBinding): (() -> Unit)? =
        binding.takeIf { !editing && it.action != GestureAction.None }?.let { bound -> { perform(bound) } }

    CompositionLocalProvider(LocalWidgetLook provides look, LocalWidgetFonts provides look.fonts) {
        WidgetBlock(modifier) {
            when (widget) {
                NativeWidget.Clock -> ClockWidget(
                    settings = look.clock,
                    onTap = actionOf(look.clock.tap),
                    onDoubleTap = actionOf(look.clock.doubleTap),
                    modifier = Modifier.fillMaxSize(),
                )
                NativeWidget.Weather, NativeWidget.Agenda, NativeWidget.Timer,
                NativeWidget.Alarm, NativeWidget.Battery, NativeWidget.Countdown -> InfoWidget(
                    widget = widget,
                    settings = settings.info,
                    type = look.posterType,
                    editing = editing,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** A composition local, so the raster need not thread every widget's settings. */
val LocalWidgetSettings = staticCompositionLocalOf { WidgetSettings() }

val LocalWidgetFonts = staticCompositionLocalOf { WidgetFonts() }

/** Only home can launch things; no-op by default so previews draw without one. */
val LocalWidgetAction = staticCompositionLocalOf<(GestureBinding) -> Unit> { {} }
