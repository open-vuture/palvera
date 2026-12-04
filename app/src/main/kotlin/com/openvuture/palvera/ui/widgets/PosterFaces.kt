package com.openvuture.palvera.ui.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.ClockFace
import com.openvuture.palvera.ui.theme.Palvera

/** Sized from the digits' ink, not the line box, so numerals reach the edges. */
@Composable
internal fun PosterFaceContent(face: ClockFace, render: ClockRender, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Stack(render, maxWidth.value, maxHeight.value)
    }
}

/** Date room is solved with the numerals; a leftover date size vanished on short widgets. */
@Composable
private fun Stack(render: ClockRender, width: Float, height: Float) {
    val family = render.font
    val padding = Palvera.space.sm.value
    val gap = Palvera.space.xs.value
    val measurer = rememberTextMeasurer()
    val widestAtReference = widestNumerals(measurer, render, family)
    val dateAtReference = dateWidth(measurer, render)
    val hasDate = dateAtReference > 0f
    val glyphs = rememberGlyphInk(family, render.sizingSample.hours + render.sizingSample.minutes)
    // Two numeral lines, the gap between them, and the date's line and gap when there is one.
    val linesDown = 2 * glyphs.height + if (hasDate) DATE_RATIO * DATE_LINE_HEIGHT else 0f
    val gaps = gap * if (hasDate) 2 else 1
    val size = minOf(
        (height - padding * 2 - gaps) / linesDown,
        (width - padding * 2) / (widestAtReference / REFERENCE_SIZE),
    ) * render.scale
    // A long date shrinks on its own rather than shrinking the numerals.
    val density = LocalDensity.current
    val dateSize = if (hasDate) minOf(size * DATE_RATIO, (width - padding * 2) / (dateAtReference / REFERENCE_SIZE)) else 0f

    Column(
        modifier = Modifier.fillMaxSize().padding(Palvera.space.sm),
        horizontalAlignment = horizontalOf(render.alignment),
        verticalArrangement = Arrangement.spacedBy(Palvera.space.xs, Alignment.CenterVertically),
    ) {
        Numeral({ render.texts.value.hours }, render.hoursColor, density.spOfDp(size), family, glyphs)
        Numeral({ render.texts.value.minutes }, render.minutesColor, density.spOfDp(size), family, glyphs)
        if (hasDate) DateLabel(render, density.spOfDp(dateSize))
    }
}

/** The widest date this clock can show, in dp at [REFERENCE_SIZE]; zero without a date. */
@Composable
private fun dateWidth(measurer: TextMeasurer, render: ClockRender): Float {
    val density = LocalDensity.current
    val date = render.sizingSample.date
    return remember(date, render.labelFont, density) {
        if (date.isNullOrEmpty()) return@remember 0f
        val style = TextStyle(fontFamily = render.labelFont, fontSize = density.spOfDp(REFERENCE_SIZE))
        with(density) { glyphWidth(measurer, date, style).toDp().value }
    }
}

/** Keyed on density too, so a font scale change measures again. */
@Composable
private fun widestNumerals(measurer: TextMeasurer, render: ClockRender, family: FontFamily): Float {
    val density = LocalDensity.current
    return remember(render.sizingSample, family, density) {
        val style = TextStyle(fontFamily = family, fontSize = density.spOfDp(REFERENCE_SIZE))
        with(density) {
            maxOf(
                measurer.tabularWidthPx(render.sizingSample.hours, style),
                measurer.tabularWidthPx(render.sizingSample.minutes, style),
            ).toDp().value
        }
    }
}

/** How wide [glyph] is drawn in [style], in pixels; zero for an empty string. */
private fun glyphWidth(measurer: TextMeasurer, glyph: String, style: TextStyle): Float =
    if (glyph.isEmpty()) 0f else measurer.measure(glyph, style, softWrap = false, maxLines = 1).size.width.toFloat()

@Composable
private fun Numeral(text: () -> String, color: Color, size: TextUnit, family: FontFamily, glyphs: GlyphInk) {
    GlyphShadow(size, Modifier.inkHeight(glyphs, size)) {
        TabularLine(
            runs = listOf(TextRun(text(), color)),
            style = TextStyle(
                fontFamily = family,
                fontSize = size,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ).withFallbackShadow(),
        )
    }
}

@Composable
private fun DateLabel(render: ClockRender, size: TextUnit) {
    val date = render.texts.value.date ?: return
    GlyphShadow(size) {
        Text(
            text = date,
            color = render.dateColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
            style = TextStyle(
                fontFamily = render.labelFont,
                fontSize = size,
                lineHeight = size * DATE_LINE_HEIGHT,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            ).withFallbackShadow(),
        )
    }
}


/** The date under the stack, as a share of the numerals' size, and its trimmed line. */
private const val DATE_RATIO = 0.2f
private const val DATE_LINE_HEIGHT = 1.2f

/** The size numerals are measured at before they are scaled to the widget. */
private const val REFERENCE_SIZE = 100f
