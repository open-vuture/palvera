package com.openvuture.palvera.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** Drawn transport shapes sized from the widget; core chevrons read as faint ticks. */
@Composable
fun TransportControls(
    isPlaying: Boolean,
    tint: Color,
    size: Dp,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    TransportButton(stringResource(R.string.widget_media_previous), tint, size, canSkipPrevious, onPrevious) { colour ->
        drawBar(colour, atStart = true)
        drawTriangle(colour, pointingRight = false, inset = BAR_WIDTH + BAR_GAP)
    }
    TransportButton(stringResource(R.string.widget_media_play_pause), tint, size, true, onPlayPause) { colour ->
        if (isPlaying) drawPause(colour) else drawTriangle(colour, pointingRight = true)
    }
    TransportButton(stringResource(R.string.widget_media_next), tint, size, canSkipNext, onNext) { colour ->
        drawTriangle(colour, pointingRight = true, trailing = BAR_WIDTH + BAR_GAP)
        drawBar(colour, atStart = false)
    }
}

/** Not IconButton: it applies .size(40.dp) after the given modifier and overrides any size. */
@Composable
private fun TransportButton(
    description: String,
    tint: Color,
    size: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
    glyph: DrawScope.(Color) -> Unit,
) {
    // Dimmed, not erased: at Material's disabled alpha the control looks broken.
    val colour = if (enabled) tint else tint.copy(alpha = UNAVAILABLE_ALPHA)

    // A path has no text shadow, so the halo is the glyph stroked wide in the scrim colour.
    val halo = Palvera.wallpaper.scrim.copy(alpha = HALO_ALPHA)

    Box(
        modifier = Modifier
            .size(maxOf(size, GridMetrics.minimumTouchTarget))
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * GLYPH_SHARE)) {
            withHalo(halo) { glyph(it) }
            glyph(colour)
        }
    }
}

/** Four 1px offsets instead of a blur: DrawScope has no blur below API 31. */
private fun DrawScope.withHalo(halo: Color, glyph: DrawScope.(Color) -> Unit) {
    val spread = size.minDimension * HALO_SPREAD

    for (dx in listOf(-spread, spread)) {
        for (dy in listOf(-spread, spread)) {
            translate(left = dx, top = dy) { glyph(halo) }
        }
    }
}

/** Drawn in a square: a clamped Modifier.size stretched the triangles to 3:1. */
private val DrawScope.glyphBox: Rect
    get() {
        val side = size.minDimension
        return Rect(
            offset = Offset((size.width - side) / 2f, (size.height - side) / 2f),
            size = Size(side, side),
        )
    }

private fun DrawScope.drawBar(colour: Color, atStart: Boolean) {
    val box = glyphBox
    val barWidth = box.width * BAR_WIDTH
    val left = if (atStart) box.left else box.right - barWidth

    drawRoundRect(
        color = colour,
        topLeft = Offset(left, box.top),
        size = Size(barWidth, box.height),
        cornerRadius = CornerRadius(barWidth * CORNER_SHARE),
    )
}

/** [inset] and [trailing] leave room for a skip glyph's bar. */
private fun DrawScope.drawTriangle(
    colour: Color,
    pointingRight: Boolean,
    inset: Float = 0f,
    trailing: Float = 0f,
) {
    val box = glyphBox
    val rounding = box.width * CORNER_SHARE * BAR_WIDTH
    val left = box.left + box.width * inset + rounding
    val right = box.right - box.width * trailing - rounding
    val middle = box.top + box.height / 2f

    val path = Path().apply {
        if (pointingRight) {
            moveTo(left, box.top + rounding)
            lineTo(right, middle)
            lineTo(left, box.bottom - rounding)
        } else {
            moveTo(right, box.top + rounding)
            lineTo(left, middle)
            lineTo(right, box.bottom - rounding)
        }
        close()
    }
    // The round-join stroke rounds the corners and grows the shape by half its width, hence the inset.
    drawPath(path, colour)
    drawPath(path, colour, style = roundedEdge())
}

private fun DrawScope.drawPause(colour: Color) {
    val box = glyphBox
    val barWidth = box.width * PAUSE_BAR_WIDTH
    val gap = box.width * PAUSE_BAR_GAP
    val left = box.left + (box.width - (barWidth * 2 + gap)) / 2f
    val corner = CornerRadius(barWidth * CORNER_SHARE)

    drawRoundRect(
        color = colour,
        topLeft = Offset(left, box.top),
        size = Size(barWidth, box.height),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = colour,
        topLeft = Offset(left + barWidth + gap, box.top),
        size = Size(barWidth, box.height),
        cornerRadius = corner,
    )
}

/** How much of its button a glyph fills. The rest is the touch target around it. */
private const val GLYPH_SHARE = 0.62f

/** The halo the drawn glyphs get, standing in for the shadow the text styles carry. */
private const val HALO_ALPHA = 0.7f
private const val HALO_SPREAD = 0.035f

/** Rounds the triangle's corners; filled alone they read as a warning sign. */
private fun DrawScope.roundedEdge() = Stroke(
    width = glyphBox.width * CORNER_SHARE * BAR_WIDTH * 2f,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round,
)

/** How round every corner is, as a share of the bar width it belongs to. */
private const val CORNER_SHARE = 0.45f

private const val BAR_WIDTH = 0.18f
private const val BAR_GAP = 0.1f
private const val PAUSE_BAR_WIDTH = 0.3f
private const val PAUSE_BAR_GAP = 0.25f

/** Visibly there, visibly not available. The Material default is invisible on a photograph. */
private const val UNAVAILABLE_ALPHA = 0.45f
