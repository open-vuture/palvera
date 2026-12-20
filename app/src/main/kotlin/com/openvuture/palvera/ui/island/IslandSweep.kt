package com.openvuture.palvera.ui.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.ui.theme.IslandMetrics
import kotlinx.coroutines.delay

/** One run of the accent line: how far it has got, and how many times round it goes in all. */
class IslandSweepRun(val laps: Float) {
    internal val progress = Animatable(DONE)

    /** Stops a run where it is; it draws nothing from here on. */
    suspend fun finish() = progress.snapTo(DONE)
}

/** An accent line running [laps] times round the capsule, then nothing: a sign that something happened, never a frame. */
@Composable
fun rememberIslandSweep(trigger: Any?, laps: Float, delayMillis: Int = 0): IslandSweepRun {
    val run = remember(laps) { IslandSweepRun(laps) }
    LaunchedEffect(trigger) {
        if (trigger == null) return@LaunchedEffect
        delay(delayMillis.toLong())
        run.progress.snapTo(0f)
        // One speed for every run, so a shorter run is shorter in time, not slower.
        run.progress.animateTo(DONE, tween((LAP_MS * laps).toInt(), easing = LinearEasing))
    }
    return run
}

/** Draws the running line on top of the capsule; a run that has finished draws nothing. */
fun Modifier.islandSweep(run: IslandSweepRun, color: Color, corner: () -> Dp): Modifier = drawWithContent {
    drawContent()
    val at = run.progress.value
    if (at >= DONE) return@drawWithContent
    val laps = run.laps

    val stroke = SWEEP_WIDTH.toPx()
    val inset = stroke / 2
    val outline = outlineFromTopCentre(inset, inset, size.width - inset, size.height - inset, (corner().toPx() - inset).coerceAtLeast(0f))
    val measure = PathMeasure().apply { setPath(outline, forceClosed = true) }
    val length = measure.length
    if (length <= 0f) return@drawWithContent

    // Grows out of the top centre, runs round clockwise, and shrinks into where its last lap ends.
    val tail = length * SEGMENT_SHARE
    val head = (length * laps + tail) * at
    val from = (head - tail).coerceAtLeast(0f)
    val to = head.coerceAtMost(length * laps)
    val visible = to - from
    if (visible <= 0f) return@drawWithContent
    // Short pieces whose opacity falls to nothing at both ends of what is visible, so neither end is ever a hard cut.
    val pieceLength = visible / PIECES
    for (index in 0 until PIECES) {
        val start = from + index * pieceLength
        val end = start + pieceLength
        val strength = kotlin.math.sin((index + 0.5f) / PIECES * kotlin.math.PI).toFloat()
        val piece = Path()
        val lapStart = kotlin.math.floor(start / length) * length
        if (end <= lapStart + length) {
            measure.getSegment(start - lapStart, end - lapStart, piece, startWithMoveTo = true)
        } else {
            measure.getSegment(start - lapStart, length, piece, startWithMoveTo = true)
            measure.getSegment(0f, end - lapStart - length, piece, startWithMoveTo = true)
        }
        drawPath(piece, color.copy(alpha = color.alpha * strength), style = Stroke(width = stroke, cap = StrokeCap.Butt))
    }
}

/** A rounded rectangle whose path starts at the middle of its top edge and goes clockwise. */
private fun outlineFromTopCentre(left: Float, top: Float, right: Float, bottom: Float, cornerRadius: Float): Path {
    val radius = minOf(cornerRadius, (right - left) / 2, (bottom - top) / 2)
    val diameter = radius * 2
    return Path().apply {
        moveTo((left + right) / 2, top)
        lineTo(right - radius, top)
        arcTo(Rect(right - diameter, top, right, top + diameter), -90f, 90f, forceMoveTo = false)
        lineTo(right, bottom - radius)
        arcTo(Rect(right - diameter, bottom - diameter, right, bottom), 0f, 90f, forceMoveTo = false)
        lineTo(left + radius, bottom)
        arcTo(Rect(left, bottom - diameter, left + diameter, bottom), 90f, 90f, forceMoveTo = false)
        lineTo(left, top + radius)
        arcTo(Rect(left, top, left + diameter, top + diameter), 180f, 90f, forceMoveTo = false)
        close()
    }
}

private const val DONE = 1f
private const val PIECES = 28

/** Time for once round, whatever the number of laps. */
private const val LAP_MS = 800
private const val SEGMENT_SHARE = 0.45f
private val SWEEP_WIDTH = 3.5.dp

/** The thin standing ring round the camera while the island rests over another app; [alpha] fades it. */
fun Modifier.islandRing(alpha: () -> Float, color: Color): Modifier = drawWithContent {
    drawContent()
    val strength = alpha()
    if (strength <= 0f) return@drawWithContent

    val stroke = IslandMetrics.ringStroke.toPx()
    drawCircle(
        color = color.copy(alpha = color.alpha * strength),
        radius = size.minDimension / 2 - stroke / 2,
        style = Stroke(width = stroke),
    )
}
