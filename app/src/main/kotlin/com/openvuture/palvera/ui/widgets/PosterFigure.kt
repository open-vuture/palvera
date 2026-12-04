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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.openvuture.palvera.data.PosterType
import com.openvuture.palvera.data.WidgetPart
import com.openvuture.palvera.data.ClockAlignment
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.fontFamilyOf

data class PosterInk(val figure: Color, val label: Color)

@Composable
fun posterInk(): PosterInk = PosterInk(inkOf(WidgetPart.Figure), inkOf(WidgetPart.Label))

/** Figure over labels inside the widget, in the family's poster face. */
@Composable
fun PosterFigure(
    figure: String?,
    labels: List<String>,
    type: PosterType,
    ink: PosterInk,
    modifier: Modifier = Modifier,
) {
    val look = LocalWidgetLook.current
    val fonts = LocalWidgetFonts.current
    val family = fontFamilyOf(fonts.figure)
    val labelFamily = fontFamilyOf(fonts.label)
    val across = horizontalOf(look.alignment)
    if (figure == null) {
        // Nothing to show yet: the labels say so, whether they are switched on or not.
        BoxWithConstraints(modifier.fillMaxSize().padding(Palvera.space.sm), contentAlignment = Alignment.Center) {
            // Sized from the widget like the normal labels, so a small widget's message still fits.
            val size = (maxHeight.value / (LABEL_LINE_HEIGHT * labels.size.coerceAtLeast(1))).coerceIn(LABEL_MIN, EMPTY_LABEL_MAX)
            Labels(labels, ink, labelFamily, LocalDensity.current.spOfDp(size), across)
        }
        return
    }
    val shownLabels = if (look.showLabels) labels else emptyList()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val padding = Palvera.space.sm
        // Labels scale with the widget; fixed sizes left tall widgets empty and short ones cramped.
        val labelSize = (maxHeight.value * LABEL_SHARE).coerceIn(LABEL_MIN, LABEL_MAX)
        val labelRoom = if (shownLabels.isEmpty()) 0f else labelSize * LABEL_LINE_HEIGHT * shownLabels.size + Palvera.space.xs.value
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val glyphs = rememberGlyphInk(family, figure)
        // Measured with each digit in the widest digit's cell, or a ticking timer changes size.
        val widthAtReference = remember(figure, family, density) {
            val style = TextStyle(fontFamily = family, fontSize = density.spOfDp(REFERENCE))
            with(density) { measurer.tabularWidthPx(figure, style).toDp().value }.coerceAtLeast(1f)
        }
        val room = maxWidth.value - padding.value * 2
        val size = minOf(
            (maxHeight.value - padding.value * 2 - labelRoom) / glyphs.height,
            room / (widthAtReference / REFERENCE),
        ).coerceAtLeast(MIN_FIGURE)

        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            horizontalAlignment = across,
            verticalArrangement = Arrangement.spacedBy(Palvera.space.xs, Alignment.CenterVertically),
        ) {
            Figure(figure, size, family, glyphs, ink)
            if (shownLabels.isNotEmpty()) Labels(shownLabels, ink, labelFamily, density.spOfDp(labelSize), across)
        }
    }
}

@Composable
private fun Figure(text: String, size: Float, family: FontFamily, glyphs: GlyphInk, ink: PosterInk) {
    val fontSize = LocalDensity.current.spOfDp(size)
    GlyphShadow(fontSize, Modifier.inkHeight(glyphs, fontSize)) {
        TabularLine(
            runs = listOf(TextRun(text, ink.figure)),
            style = TextStyle(
                fontFamily = family,
                fontSize = fontSize,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ).withFallbackShadow(),
        )
    }
}

@Composable
private fun Labels(labels: List<String>, ink: PosterInk, family: FontFamily, size: TextUnit, across: Alignment.Horizontal, modifier: Modifier = Modifier) {
    GlyphShadow(size, modifier) {
        Column(horizontalAlignment = across) {
            for (label in labels) {
                Text(
                    text = label,
                    color = ink.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = family, fontSize = size, fontWeight = FontWeight.Medium, lineHeight = size * LABEL_LINE_HEIGHT)
                        .withFallbackShadow(),
                )
            }
        }
    }
}

internal fun horizontalOf(alignment: ClockAlignment): Alignment.Horizontal = when (alignment) {
    ClockAlignment.Start -> Alignment.Start
    ClockAlignment.Center -> Alignment.CenterHorizontally
    ClockAlignment.End -> Alignment.End
}

/** The label lines: medium weight, a share of the widget's height within a readable range. */
private const val LABEL_SHARE = 0.12f
private const val LABEL_MIN = 12f
/** High enough that a large widget's label keeps growing with it. */
private const val LABEL_MAX = 56f

/** The message of a widget with nothing to show yet: a readable line, never a headline. */
private const val EMPTY_LABEL_MAX = 20f
private const val LABEL_LINE_HEIGHT = 1.3f

private const val REFERENCE = 100f
private const val MIN_FIGURE = 12f

