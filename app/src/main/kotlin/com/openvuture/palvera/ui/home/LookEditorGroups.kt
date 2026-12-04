package com.openvuture.palvera.ui.home

import android.os.Build
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.BackgroundStyle
import com.openvuture.palvera.data.ClockAlignment
import com.openvuture.palvera.data.ClockFace
import com.openvuture.palvera.data.FontChoice
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.WidgetBackground
import com.openvuture.palvera.data.WidgetFontRole
import com.openvuture.palvera.data.WidgetInk
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.data.WidgetPart
import com.openvuture.palvera.data.isPoster
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.ui.settings.PopoutChoice
import com.openvuture.palvera.ui.settings.SettingsGroup
import com.openvuture.palvera.ui.settings.SwitchRow

@Composable
internal fun EditorScope.AlignmentChoice() {
    LookChoice(
        title = stringResource(R.string.widget_clock_alignment),
        options = ClockAlignment.entries,
        selected = look.alignment,
        labelOf = { stringResource(it.labelRes) },
        lookWith = { current, alignment -> current.copy(alignment = alignment) },
        // Narrower than the band, so Left and Right visibly move the widget to that side.
        previewWidthShare = ALIGNMENT_PREVIEW_SHARE,
    )
}

@Composable
internal fun EditorScope.InfoStyleGroup() {
    SettingsGroup(title = stringResource(R.string.widget_section_style)) {
        AlignmentChoice()
        SwitchRow(
            title = stringResource(R.string.widget_style_text),
            checked = look.showLabels,
            onChange = { on -> onLook { it.copy(showLabels = on) } },
        )
    }
}

@Composable
internal fun EditorScope.FontGroup(native: NativeWidget, onUpload: (WidgetFontRole) -> Unit, onDeleteFont: (String) -> Unit) {
    SettingsGroup(title = stringResource(R.string.widget_section_font)) {
        WidgetFontsChoice(
            widget = native,
            look = look,
            onPick = { role, choice: FontChoice -> onLook { it.withFont(role, choice) } },
            onUpload = onUpload,
            onDeleteFont = onDeleteFont,
        )
    }
}

@Composable
internal fun EditorScope.ColoursGroup(native: NativeWidget) {
    val parts = partsOf(native, look)
    SettingsGroup(title = stringResource(R.string.widget_section_colours)) {
        if (native == NativeWidget.Clock && parts.count { it in WidgetPart.clockTime } > 1) {
            // Hours, colon, minutes and seconds in one go; it names a colour only while they agree.
            val shared = WidgetPart.clockTime.filter { it in parts }.map(look::inkOf).distinct().singleOrNull()
            PopoutChoice(
                title = stringResource(R.string.widget_whole_clock),
                options = WidgetInk.entries,
                selected = shared ?: WidgetInk.Accent,
                labelOf = { stringResource(it.labelRes) },
                valueText = if (shared == null) stringResource(R.string.widget_ink_mixed) else null,
                selectedIsApproximate = shared == null,
                onSelect = { ink -> onLook { current -> WidgetPart.clockTime.fold(current) { look, part -> look.withInk(part, ink) } } },
                preview = { ink -> PreviewWith(WidgetPart.clockTime.fold(look) { current, part -> current.withInk(part, ink) }) },
                previewIsPicture = true,
            )
        }
        for (part in parts) {
            LookChoice(
                title = stringResource(part.labelRes),
                options = WidgetInk.entries,
                selected = look.inkOf(part),
                labelOf = { stringResource(it.labelRes) },
                lookWith = { current, ink -> current.withInk(part, ink) },
            )
        }
        BackgroundRows()
    }
}

/** Backdrop style (none, block, shadow) with its own rows inline, never in a popout. */
@Composable
private fun EditorScope.BackgroundRows() {
    val background = look.background
    fun WidgetLook.with(change: WidgetBackground): WidgetLook = copy(background = change)
    LookChoice(
        title = stringResource(R.string.widget_section_background),
        options = BackgroundStyle.entries,
        selected = background.style,
        labelOf = { stringResource(it.labelRes) },
        lookWith = { current, style -> current.with(current.background.copy(style = style)) },
    )
    if (background.style == BackgroundStyle.None) return
    LookChoice(
        title = stringResource(R.string.widget_background_colour),
        options = WidgetInk.entries,
        selected = background.inkOrDefault,
        labelOf = { stringResource(it.labelRes) },
        lookWith = { current, ink -> current.with(current.background.copy(ink = ink)) },
    )
    if (background.style != BackgroundStyle.Block) return
    val opacities = tenths(from = MIN_OPACITY_TENTHS)
    LookChoice(
        title = stringResource(R.string.widget_opacity),
        options = opacities,
        selected = nearest(opacities, background.opacity),
        labelOf = { percentOf(it) },
        lookWith = { current, opacity -> current.with(current.background.copy(opacity = opacity)) },
        selectedIsApproximate = background.opacity !in opacities,
        valueText = percentOf(background.opacity),
    )
    // The blur needs RenderEffect; below Android 12 it would change nothing.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val blurs = tenths(from = 0)
        LookChoice(
            title = stringResource(R.string.widget_blur),
            options = blurs,
            selected = nearest(blurs, background.blur),
            labelOf = { percentOf(it) },
            lookWith = { current, blur -> current.with(current.background.copy(blur = blur)) },
            selectedIsApproximate = background.blur !in blurs,
            valueText = percentOf(background.blur),
        )
    }
}

/** App widget plate and border as plain rows: its host view cannot be drawn twice for a preview. */
@Composable
internal fun AppWidgetGroup(widget: HomeItem.Widget, actions: WidgetEditorActions) {
    SettingsGroup(title = stringResource(R.string.widget_section_background)) {
        SwitchRow(
            title = stringResource(R.string.widget_section_background),
            checked = widget.showBackground,
            onChange = { actions.onDecorate(it, widget.showBorder) },
        )
        if (widget.showBackground) {
            val opacities = tenths(from = MIN_OPACITY_TENTHS)
            PopoutChoice(
                title = stringResource(R.string.widget_opacity),
                options = opacities,
                selected = nearest(opacities, widget.backgroundOpacity),
                labelOf = { percentOf(it) },
                onSelect = actions.onOpacity,
                selectedIsApproximate = widget.backgroundOpacity !in opacities,
                valueText = percentOf(widget.backgroundOpacity),
            )
        }
        SwitchRow(
            title = stringResource(R.string.widget_border),
            checked = widget.showBorder,
            onChange = { actions.onDecorate(widget.showBackground, it) },
        )
    }
}

@Composable
private fun EditorScope.PreviewWith(changed: WidgetLook) {
    WidgetOnWallpaper(widget.copy(look = changed), wallpaper, aspect, Modifier.height(PREVIEW_HEIGHT))
}

/** The parts a widget draws as it is set now: no Seconds row while the seconds are off. */
internal fun partsOf(native: NativeWidget, look: WidgetLook): List<WidgetPart> {
    if (native != NativeWidget.Clock) {
        return if (look.showLabels) listOf(WidgetPart.Figure, WidgetPart.Label) else listOf(WidgetPart.Figure)
    }
    val clock = look.clock
    return buildList {
        add(WidgetPart.Hours)
        // Only a face that writes the time as one line has a colon between its parts.
        if (clock.face in ONE_LINE_FACES) add(WidgetPart.Separator)
        add(WidgetPart.Minutes)
        if (clock.showSeconds && !clock.face.isPoster) add(WidgetPart.Seconds)
        if (clock.showsDate) add(WidgetPart.Date)
    }
}

private val ONE_LINE_FACES = setOf(ClockFace.Stacked, ClockFace.Inline, ClockFace.TimeOnly)

private const val ALIGNMENT_PREVIEW_SHARE = 0.6f

/** Opacity starts at 10%: a block at nothing is no block. */
private const val MIN_OPACITY_TENTHS = 1
