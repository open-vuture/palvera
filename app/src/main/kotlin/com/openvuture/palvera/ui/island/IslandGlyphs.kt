package com.openvuture.palvera.ui.island

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/** Drawn in a unit square scaled to [size]; Material's extended icon set costs ~1 MB. */

@Composable
fun ChargingGlyph(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Filled, not stroked, so it stays readable at 16dp.
        val bolt = Path().apply {
            moveTo(w * 0.55f, 0f)
            lineTo(w * 0.20f, h * 0.55f)
            lineTo(w * 0.45f, h * 0.55f)
            lineTo(w * 0.40f, h)
            lineTo(w * 0.80f, h * 0.42f)
            lineTo(w * 0.52f, h * 0.42f)
            close()
        }
        drawPath(bolt, color)
    }
}

@Composable
fun AlarmGlyph(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * STROKE_FRACTION)

        drawCircle(
            color = color,
            radius = w * 0.38f,
            center = Offset(w / 2, h * 0.55f),
            style = stroke,
        )

        // Ten past ten reads as a clock face.
        drawLine(
            color = color,
            start = Offset(w / 2, h * 0.55f),
            end = Offset(w / 2, h * 0.30f),
            strokeWidth = w * STROKE_FRACTION,
        )
        drawLine(
            color = color,
            start = Offset(w / 2, h * 0.55f),
            end = Offset(w * 0.72f, h * 0.62f),
            strokeWidth = w * STROKE_FRACTION,
        )
    }
}

@Composable
fun MediaGlyph(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // A note: a filled head and the stem it hangs from.
        drawOval(
            color = color,
            topLeft = Offset(w * 0.08f, h * 0.62f),
            size = Size(w * 0.42f, h * 0.32f),
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.78f),
            end = Offset(w * 0.50f, h * 0.10f),
            strokeWidth = w * STROKE_FRACTION,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.10f),
            end = Offset(w * 0.88f, h * 0.24f),
            strokeWidth = w * STROKE_FRACTION,
        )
    }
}

@Composable
fun NotificationGlyph(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // A bell: a dome on a lip, with the clapper below it.
        val bell = Path().apply {
            moveTo(w * 0.18f, h * 0.70f)
            cubicTo(w * 0.18f, h * 0.20f, w * 0.82f, h * 0.20f, w * 0.82f, h * 0.70f)
            close()
        }
        drawPath(bell, color)
        drawLine(
            color = color,
            start = Offset(w * 0.12f, h * 0.72f),
            end = Offset(w * 0.88f, h * 0.72f),
            strokeWidth = w * STROKE_FRACTION,
        )
        drawCircle(color = color, radius = w * 0.10f, center = Offset(w / 2, h * 0.86f))
    }
}

/** One weight for all four, so they read as a set rather than as four separate drawings. */
private const val STROKE_FRACTION = 0.10f
