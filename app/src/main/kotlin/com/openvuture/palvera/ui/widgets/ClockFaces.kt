package com.openvuture.palvera.ui.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.ClockAlignment
import com.openvuture.palvera.data.ClockFace
import com.openvuture.palvera.data.isPoster
import com.openvuture.palvera.data.WidgetFontRole
import com.openvuture.palvera.data.WidgetPart
import com.openvuture.palvera.ui.theme.Palvera

/** Shared sizing for the five faces; ClockRender arrives fully resolved, a face is only layout. */
@Immutable
data class ClockRender(
    /** Behind a State so a tick recomposes only the lines, not BoxWithConstraints (jank on the Pixel). */
    val texts: State<ClockTexts>,
    /** Widest-instant strings for sizing; live time would re-add the tick and resize through the day. */
    val sizingSample: ClockTexts,
    val font: FontFamily,
    /** The figures' ink; their lines are only that tall, so they centre and fill by what is drawn. */
    val glyphs: GlyphInk,
    /** The date's font: the wallpaper's widget text font, beside the numbers font of the time. */
    val labelFont: FontFamily,
    /** Each part's colour; a time written as one string colours its runs with them. */
    val hoursColor: Color,
    /** The colon between hours and minutes, on the faces that write the time as one line. */
    val separatorColor: Color,
    val minutesColor: Color,
    val secondsColor: Color,
    val dateColor: Color,
    val alignment: ClockAlignment,
    /** Multiplies every derived size. The user's own knob on top of the widget's height. */
    val scale: Float,
)

/** What the clock currently reads. Replaced wholesale on every tick. */
@Immutable
data class ClockTexts(
    val time: String,
    /** [time] in runs by part, so its hours, minutes and seconds can differ in colour. */
    val timeParts: List<TimePart>,
    val hours: String,
    val minutes: String,
    /** Empty unless the seconds are shown; the faces with a line per part give them one. */
    val seconds: String,
    /** Null when the face has no date or the user turned it off. */
    val date: String?,
)

@Composable
fun ClockFaceContent(face: ClockFace, render: ClockRender, modifier: Modifier = Modifier) {
    if (face.isPoster) {
        PosterFaceContent(face, render, modifier)
        return
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxSize().padding(Palvera.space.sm),
        // The whole clock moves to the side, not only its lines against each other.
        contentAlignment = when (render.alignment) {
            ClockAlignment.Start -> Alignment.CenterStart
            ClockAlignment.Center -> Alignment.Center
            ClockAlignment.End -> Alignment.CenterEnd
        },
    ) {
        // Captured before Column/Row: @LayoutScopeMarker hides this scope inside them.
        val fit = rememberClockFit(render, maxWidth, maxHeight)

        when (face) {
            ClockFace.Stacked -> Stacked(render, fit.sizeFor(face))
            ClockFace.Split -> Split(render, fit.sizeFor(face))
            ClockFace.Inline -> Inline(render, fit.sizeFor(face))
            ClockFace.TimeOnly -> TimeOnly(render, fit.sizeFor(face))
            ClockFace.VerticalDigits -> VerticalDigits(render, fit.sizeFor(face))
            ClockFace.PosterStack -> Unit
        }
    }
}

@Composable
private fun Stacked(render: ClockRender, size: FittedSizes) {
    ClockColumn(render, gap = DATE_GAP) {
        TimeLine(render, size.time)
        DateLine(render, size.date)
    }
}

@Composable
private fun Split(render: ClockRender, size: FittedSizes) {
    ClockColumn(render, gap = figureGap(size.time)) {
        ClockLine({ render.texts.value.hours }, render.hoursColor, size.time, render)
        ClockLine({ render.texts.value.minutes }, render.minutesColor, size.time, render)
        SecondsLine(render, size.time)
        DateLine(render, size.date, topGap = DATE_GAP)
    }
}

@Composable
private fun Inline(render: ClockRender, size: FittedSizes) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(INLINE_GAP),
    ) {
        TimeLine(render, size.time)
        if (render.texts.value.date != null) {
            ClockLine({ render.texts.value.date.orEmpty() }, render.dateColor, size.date, render, role = WidgetFontRole.Label)
        }
    }
}

@Composable
private fun TimeOnly(render: ClockRender, size: FittedSizes) {
    ClockColumn(render) {
        TimeLine(render, size.time)
    }
}

/** Hours over minutes, as large as the widget allows and with nothing else in it. */
@Composable
private fun VerticalDigits(render: ClockRender, size: FittedSizes) {
    ClockColumn(render, gap = figureGap(size.time)) {
        ClockLine({ render.texts.value.hours }, render.hoursColor, size.time, render)
        ClockLine({ render.texts.value.minutes }, render.minutesColor, size.time, render)
        SecondsLine(render, size.time)
    }
}

/** Ink-high lines would touch, and stacked hours and minutes would read as one number. */
@Composable
private fun figureGap(size: TextUnit): Dp = with(LocalDensity.current) { size.toDp() * FIGURE_GAP }

@Composable
private fun ClockColumn(
    render: ClockRender,
    gap: Dp = Dp.Hairline,
    content: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = when (render.alignment) {
            ClockAlignment.Start -> Alignment.Start
            ClockAlignment.Center -> Alignment.CenterHorizontally
            ClockAlignment.End -> Alignment.End
        },
        verticalArrangement = Arrangement.spacedBy(gap),
        content = { content() },
    )
}

/** Background per line, so a block hugs the glyphs instead of one rectangle over the wallpaper. */
@Composable
private fun ClockLine(
    /** A lambda, so the state read happens **here** and not in the face above. */
    text: () -> String,
    color: Color,
    size: TextUnit,
    render: ClockRender,
    modifier: Modifier = Modifier,
    role: WidgetFontRole = WidgetFontRole.Figure,
) {
    val inked = if (role == WidgetFontRole.Figure) modifier.inkHeight(render.glyphs, size) else modifier
    GlyphShadow(size, inked) {
        if (role == WidgetFontRole.Figure) {
            TabularLine(listOf(TextRun(text(), color)), clockStyle(render, size, role))
        } else {
            Text(
                text = text(),
                style = clockStyle(render, size, role),
                color = color,
                maxLines = 1,
                softWrap = false,
                // Never clipped: the trimmed line box is tighter than the ink.
                overflow = TextOverflow.Visible,
                textAlign = textAlignOf(render.alignment),
            )
        }
    }
}

/** The time as one line, each run in its part's colour. */
@Composable
private fun TimeLine(render: ClockRender, size: TextUnit) {
    val runs = render.texts.value.timeParts.map { run ->
        val color = when (run.part) {
            WidgetPart.Minutes -> render.minutesColor
            WidgetPart.Seconds -> render.secondsColor
            WidgetPart.Separator -> render.separatorColor
            else -> render.hoursColor
        }
        TextRun(run.text, color)
    }
    GlyphShadow(size, Modifier.inkHeight(render.glyphs, size)) { TabularLine(runs, clockStyle(render, size)) }
}

/** The seconds on a line of their own, on the faces that give every part one. */
@Composable
private fun SecondsLine(render: ClockRender, size: TextUnit) {
    if (render.texts.value.seconds.isEmpty()) return
    ClockLine({ render.texts.value.seconds }, render.secondsColor, size, render)
}

@Composable
private fun DateLine(render: ClockRender, size: TextUnit, topGap: Dp = Dp.Hairline) {
    if (render.texts.value.date == null) return
    ClockLine(
        text = { render.texts.value.date.orEmpty() },
        color = render.dateColor,
        size = size,
        render = render,
        modifier = Modifier.padding(top = topGap),
        role = WidgetFontRole.Label,
    )
}

/** Font padding off and line-height trimmed, or stacked hours and minutes read as two numbers. */
@Composable
private fun clockStyle(render: ClockRender, size: TextUnit, role: WidgetFontRole = WidgetFontRole.Figure) = TextStyle(
    fontFamily = if (role == WidgetFontRole.Figure) render.font else render.labelFont,
    fontSize = size,
    lineHeight = size * LINE_HEIGHT,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both,
    ),
).withFallbackShadow()

private fun textAlignOf(alignment: ClockAlignment) = when (alignment) {
    ClockAlignment.Start -> TextAlign.Start
    ClockAlignment.Center -> TextAlign.Center
    ClockAlignment.End -> TextAlign.End
}

@Immutable
data class FittedSizes(
    val time: TextUnit,
    val date: TextUnit,
)

/** Face sizes from measured widest strings; the date shrinks alone, nothing is dropped. */
@Composable
private fun rememberClockFit(render: ClockRender, width: Dp, height: Dp): ClockFit {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = clockStyle(render, density.spOfDp(REFERENCE_SIZE))
    val labelStyle = clockStyle(render, density.spOfDp(REFERENCE_SIZE), WidgetFontRole.Label)
    val sample = render.sizingSample
    val reference = remember(sample, style, labelStyle, density, render.glyphs) {
        // The digits as they are drawn, each in the widest digit's cell.
        fun measure(text: String?, textStyle: TextStyle, tabular: Boolean): Measured {
            if (text.isNullOrEmpty()) return Measured.NONE
            if (tabular) {
                val widthPx = measurer.tabularWidthPx(text, textStyle)
                return Measured(with(density) { widthPx.toDp().value }, render.glyphs.height * REFERENCE_SIZE)
            }
            val laid = measurer.measure(text, textStyle, softWrap = false, maxLines = 1)
            return with(density) { Measured(laid.size.width.toDp().value, laid.size.height.toDp().value) }
        }
        ReferenceLines(
            time = measure(sample.time, style, tabular = true),
            hours = measure(sample.hours, style, tabular = true),
            minutes = measure(sample.minutes, style, tabular = true),
            seconds = measure(sample.seconds, style, tabular = true),
            date = measure(sample.date, labelStyle, tabular = false),
        )
    }
    return ClockFit(reference, width.value, height.value, render.scale.coerceIn(MIN_SCALE, MAX_SCALE), density)
}

/** A line drawn at [REFERENCE_SIZE], in dp. */
private data class Measured(val width: Float, val height: Float) {
    companion object {
        val NONE = Measured(0f, 0f)
    }
}

private data class ReferenceLines(
    val time: Measured,
    val hours: Measured,
    val minutes: Measured,
    val seconds: Measured,
    val date: Measured,
)

private class ClockFit(
    private val lines: ReferenceLines,
    private val width: Float,
    private val height: Float,
    /** The user's knob: it only ever shrinks what fits. */
    private val scale: Float,
    private val density: Density,
) {
    fun sizeFor(face: ClockFace): FittedSizes {
        val hasDate = lines.date.width > 0f
        // The seconds take a line of their own on the faces that give every part one.
        val digits = listOfNotNull(lines.hours, lines.minutes, lines.seconds.takeIf { it.width > 0f })
        val date = if (hasDate) lines.date else Measured.NONE
        val dateGap = if (hasDate) DATE_GAP.value else 0f
        return when (face) {
            ClockFace.Stacked -> column(listOf(lines.time), date, dateGap)
            ClockFace.Split -> column(digits, date, dateGap)
            ClockFace.VerticalDigits -> column(digits, Measured.NONE, 0f)
            ClockFace.TimeOnly -> column(listOf(lines.time), Measured.NONE, 0f)
            ClockFace.Inline -> row(date)
            ClockFace.PosterStack -> FittedSizes(density.spOfDp(MIN_SIZE), density.spOfDp(MIN_SIZE))
        }
    }

    private fun column(stack: List<Measured>, date: Measured, dateGap: Float): FittedSizes {
        val across = stack.maxOf { it.width }
        val gaps = (stack.size - 1) * FIGURE_GAP * REFERENCE_SIZE
        val down = stack.sumOf { it.height.toDouble() }.toFloat() + gaps + date.height * DATE_RATIO
        val time = fitted(across, down, fixedDown = dateGap)
        return FittedSizes(density.spOfDp(time), density.spOfDp(dateSize(date, time)))
    }

    /** Time and date side by side on one line, the date at its ratio. */
    private fun row(date: Measured): FittedSizes {
        val across = lines.time.width + date.width * DATE_RATIO
        val down = maxOf(lines.time.height, date.height * DATE_RATIO)
        val time = fitted(across, down, fixedAcross = if (date.width > 0f) INLINE_GAP.value else 0f)
        return FittedSizes(density.spOfDp(time), density.spOfDp(time * DATE_RATIO))
    }

    /** The largest size at which [across] x [down] (per [REFERENCE_SIZE]) fits. */
    private fun fitted(across: Float, down: Float, fixedAcross: Float = 0f, fixedDown: Float = 0f): Float {
        val byWidth = if (across > 0f) (width - fixedAcross) / across * REFERENCE_SIZE else MAX_SIZE
        val byHeight = if (down > 0f) (height - fixedDown) / down * REFERENCE_SIZE else MAX_SIZE
        return (minOf(byWidth, byHeight) * scale).coerceIn(MIN_SIZE, MAX_SIZE)
    }

    /** The date at its ratio of [time], unless that is wider than the box. */
    private fun dateSize(date: Measured, time: Float): Float {
        if (date.width <= 0f) return time * DATE_RATIO
        val widest = width / date.width * REFERENCE_SIZE
        return minOf(time * DATE_RATIO, widest).coerceAtLeast(MIN_SIZE)
    }
}

/** The date next to the time it belongs to: secondary, still readable. */
private const val DATE_RATIO = 0.32f

/** Every line is measured at this size and scaled from it. */
private const val REFERENCE_SIZE = 100f

private const val MIN_SIZE = 10f
/** No real ceiling: a larger widget gets a larger clock; 220 stopped it growing. */
private const val MAX_SIZE = 2000f

/** Guards the arithmetic against a stored value from a build whose range was different. */
private const val MIN_SCALE = 0.4f
private const val MAX_SCALE = 1f

private val DATE_GAP = 4.dp

private val INLINE_GAP = 8.dp

private const val LINE_HEIGHT = 1.08f

/** Between stacked figure lines, per unit of their size. */
private const val FIGURE_GAP = 0.12f
