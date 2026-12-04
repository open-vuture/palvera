package com.openvuture.palvera.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.FontChoice
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetFontRole
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.ui.settings.FontPicker

@Composable
fun WidgetFontsChoice(
    widget: NativeWidget,
    look: WidgetLook,
    onPick: (WidgetFontRole, FontChoice) -> Unit,
    onUpload: (WidgetFontRole) -> Unit,
    onDeleteFont: (String) -> Unit,
) {
    val fonts = look.fonts
    for ((role, title) in fontRowsOf(widget, look)) {
        FontPicker(
            title = stringResource(title),
            selected = if (role == WidgetFontRole.Figure) fonts.figure else fonts.label,
            onSelect = { onPick(role, it) },
            onUpload = { onUpload(role) },
            onDeleteFont = onDeleteFont,
        )
    }
}

internal fun fontRowsOf(widget: NativeWidget, look: WidgetLook): List<Pair<WidgetFontRole, Int>> {
    // A label switched off has no font to choose.
    val labels = look.showLabels
    val (figure, label) = when (widget) {
        NativeWidget.Clock -> R.string.widget_font_clock to R.string.widget_font_date.takeIf { look.clock.showsDate }
        NativeWidget.Weather -> R.string.widget_font_temperature to R.string.widget_font_city
        NativeWidget.Agenda -> R.string.widget_font_time to R.string.widget_font_event
        NativeWidget.Timer -> R.string.widget_font_time to R.string.widget_font_label
        NativeWidget.Alarm -> R.string.widget_font_time to R.string.widget_font_day
        NativeWidget.Battery -> R.string.widget_font_charge to R.string.widget_font_status
        NativeWidget.Countdown -> R.string.widget_font_days to R.string.widget_font_title
    }
    val shownLabel = label.takeIf { widget == NativeWidget.Clock || labels }
    return listOfNotNull(WidgetFontRole.Figure to figure, shownLabel?.let { WidgetFontRole.Label to it })
}
