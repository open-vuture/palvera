package com.openvuture.palvera.ui.widgets

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import kotlin.math.roundToInt

/** Where glyphs draw, per unit of font size, from the baseline (top is negative). */
@Immutable
data class GlyphInk(val top: Float, val bottom: Float) {
    val height: Float get() = bottom - top
}

/** Every digit is included, so a figure that ticks to a taller or lower digit never leaves its box. */
@Composable
fun rememberGlyphInk(family: FontFamily, text: String, weight: FontWeight = FontWeight.Normal): GlyphInk {
    val typeface = LocalFontFamilyResolver.current.resolve(family, weight).value as? Typeface
    return remember(typeface, text) { glyphInk(typeface, DIGITS + text) }
}

private fun glyphInk(typeface: Typeface?, text: String): GlyphInk {
    val paint = Paint().apply {
        this.typeface = typeface
        textSize = MEASURE_PX
    }
    val bounds = Rect()
    paint.getTextBounds(text, 0, text.length, bounds)
    if (bounds.height() == 0) {
        val metrics = paint.fontMetrics
        return GlyphInk(metrics.ascent / MEASURE_PX, metrics.descent / MEASURE_PX)
    }
    return GlyphInk(bounds.top / MEASURE_PX, bounds.bottom / MEASURE_PX)
}

/** Only the ink's height: an uploaded face with a deep descent sat high in its frame. Never clipped. */
fun Modifier.inkHeight(ink: GlyphInk, fontSize: TextUnit): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val baseline = placeable[FirstBaseline]
    if (baseline == AlignmentLine.Unspecified) {
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val sizePx = fontSize.toPx()
    val top = (baseline + ink.top * sizePx).roundToInt()
    layout(placeable.width, (ink.height * sizePx).roundToInt()) { placeable.place(0, -top) }
}

private const val MEASURE_PX = 100f
