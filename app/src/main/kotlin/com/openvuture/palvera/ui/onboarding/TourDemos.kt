package com.openvuture.palvera.ui.onboarding

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.ui.theme.Palvera

/** Looping finger demo of the card's gesture on the real screen; the swipe peeks the drawer. */
@Composable
internal fun TourDemo(step: TourStep, scene: TourScene, spot: Spotlight, size: Offset) {
    val loopMs = when (step) {
        TourStep.SwipeUp -> SWIPE_LOOP_MS
        TourStep.HoldToEdit -> HOLD_LOOP_MS
        TourStep.Alphabet -> EDGE_LOOP_MS
        else -> return
    }
    // Read only in the draw below and in the frame loop: the demo never recomposes per frame.
    var elapsed by remember(step) { mutableLongStateOf(0L) }
    LaunchedEffect(step) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { now ->
            elapsed = (now - start) % loopMs
            if (step == TourStep.SwipeUp) {
                val open = ease(phase(elapsed, 300, 600)) * (1f - ease(phase(elapsed, 2400, 500)))
                scene.previewDrawer(open * DRAWER_PEEK)
            }
        }
    }
    if (step == TourStep.SwipeUp) DisposableEffect(Unit) { onDispose { scene.previewDrawer(0f) } }

    val ink = Palvera.wallpaper.onWallpaper
    val shadow = MaterialTheme.colorScheme.scrim
    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = elapsed
        when (step) {
            TourStep.SwipeUp -> {
                val up = ease(phase(t, 300, 600))
                if (t in 300..1100) finger(Offset(size.x / 2, size.y * (0.93f - 0.14f * up)), ink, shadow)
            }
            TourStep.HoldToEdit -> if (t in 400..1100) {
                finger(spot.center, ink, shadow)
                val ring = RING.toPx()
                drawArc(
                    color = ink,
                    startAngle = -90f,
                    sweepAngle = 360f * phase(t, 400, 500),
                    useCenter = false,
                    topLeft = spot.center - Offset(ring, ring),
                    size = Size(ring * 2, ring * 2),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            TourStep.Alphabet -> if (t in 300..2200) {
                val travel = EDGE_TRAVEL.toPx()
                val slide = ease(phase(t, 300, 1600))
                finger(Offset(spot.center.x, spot.center.y - travel / 2 + travel * slide), ink, shadow)
            }
            else -> Unit
        }
    }
}

private fun DrawScope.finger(at: Offset, ink: Color, shadow: Color) {
    drawCircle(shadow.copy(alpha = 0.35f), radius = FINGER.toPx() / 2 + 2.dp.toPx(), center = at)
    drawCircle(ink.copy(alpha = 0.55f), radius = FINGER.toPx() / 2, center = at)
}

/** How far [t] has come through a part that starts at [from] and lasts [length], 0 to 1. */
private fun phase(t: Long, from: Int, length: Int): Float = ((t - from).toFloat() / length).coerceIn(0f, 1f)

private val easing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private fun ease(x: Float) = easing.transform(x)

private const val SWIPE_LOOP_MS = 3600L
private const val HOLD_LOOP_MS = 3400L
private const val EDGE_LOOP_MS = 3200L
/** The drawer comes out to here and no further: the text in the middle stays readable. */
private const val DRAWER_PEEK = 0.28f
private val FINGER = 44.dp
private val RING = 36.dp
private val EDGE_TRAVEL = 120.dp
