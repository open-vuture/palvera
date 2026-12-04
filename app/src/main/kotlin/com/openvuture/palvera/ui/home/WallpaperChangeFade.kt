package com.openvuture.palvera.ui.home

import androidx.compose.animation.core.tween
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.launcher.live.TurnAngle
import com.openvuture.palvera.launcher.live.WallpaperTransitionClock
import com.openvuture.palvera.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Widget reveal (0..1) around a wallpaper change or a turn, drawn with [revealFromBlur]. */
@Composable
fun widgetRevealDuringWallpaperChange(depthPending: Boolean): State<Float> {
    val changing by WallpaperTransitionClock.running.collectAsState()
    val orientation = LocalConfiguration.current.orientation
    val currentOrientation by rememberUpdatedState(orientation)
    val pending by rememberUpdatedState(depthPending)
    var laidOutFor by remember { mutableIntStateOf(orientation) }
    var hiddenByTurn by remember { mutableStateOf(false) }
    var hiddenAtMs by remember { mutableLongStateOf(0L) }
    // The activity is recreated after a write; the new one resumes the reveal where it was.
    val alpha = remember { Animatable(if (changing) 0f else revealAfterRecreate()) }
    LaunchedEffect(changing, orientation) {
        // Turn only: no pause, a short cutout wait and a quick reveal.
        if (orientation != laidOutFor) {
            hiddenByTurn = true
            hiddenAtMs = System.nanoTime() / NANOS_PER_MS
            TurnAngle.trace { "widgets: hidden for orientation $orientation, clock ${WallpaperTransitionClock.running.value}" }
            alpha.snapTo(0f)
            laidOutFor = orientation
            // A quick turn raises the clock a frame or two late, so only then is it given that moment.
            if (!WallpaperTransitionClock.running.value && !turnJustEnded()) delay(TURN_START_MS)
            WallpaperTransitionClock.running.first { !it }
            TurnAngle.trace { "widgets: clock down" }
        }
        if (changing) {
            alpha.snapTo(0f)
        } else if (alpha.value < 1f && !hiddenByTurn && revealLeftMs() > 0) {
            // A recreated activity whose reveal had already begun: it goes on from where it is.
            alpha.animateTo(1f, tween(revealLeftMs().toInt(), easing = Motion.Reveal))
        } else if (alpha.value < 1f) {
            alpha.snapTo(0f)
            // Restarts on a newer change or when the turn's clock comes down; the cutout may not be cached.
            val pictureEnded = WallpaperTransitionClock.endedAtMs
            val afterTurn = hiddenByTurn && pauseLeftMs() == 0L && (pictureEnded == null || pictureEnded < hiddenAtMs - SETTLED_PAUSE_MS)
            TurnAngle.trace { "widgets: pause ${pauseLeftMs()} ms, after turn $afterTurn" }
            // Cutout and pause are waited on together from the change's end, never with no wait at all.
            withTimeoutOrNull(if (afterTurn) TURN_DEPTH_WAIT_MS else maxOf(depthWaitLeftMs(), TURN_DEPTH_WAIT_MS)) { snapshotFlow { pending }.first { !it } }
            delay(pauseLeftMs())
            // Past the frames that lay the board out anew, so the reveal does not start on them.
            TurnAngle.trace { "widgets: depth ready" }
            repeat(SETTLE_FRAMES) { withFrameNanos { } }
            if (!afterTurn && RevealMemory.startedAtMs.let { it == null || it < (WallpaperTransitionClock.endedAtMs ?: 0) }) {
                RevealMemory.startedAtMs = nowMs()
            }
            alpha.animateTo(1f, if (afterTurn) Motion.turnReveal() else Motion.reveal())
            hiddenByTurn = false
            TurnAngle.trace { "widgets: shown" }
        }
    }
    return remember { derivedStateOf { if (currentOrientation != laidOutFor) 0f else alpha.value } }
}

/** Transparent and blurred at 0, sharp and opaque at 1; only fades before Android 12. */
fun GraphicsLayerScope.revealFromBlur(progress: Float) {
    alpha = progress
    val radius = REVEAL_BLUR.toPx() * (1f - progress)
    renderEffect = if (radius < MIN_BLUR_PX || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) null else BlurEffect(radius, radius, TileMode.Decal)
}

private val REVEAL_BLUR = 18.dp
private const val MIN_BLUR_PX = 0.5f

/** A drawn turn ended a moment ago: this orientation change is its end, not a quick turn. */
private fun turnJustEnded(): Boolean {
    val endedAt = WallpaperTransitionClock.turnEndedAtMs ?: return false
    return System.nanoTime() / NANOS_PER_MS - endedAt < TURN_JUST_ENDED_MS
}

/** When the last picture change's reveal began, kept outside the activity so a recreated one finds it. */
private object RevealMemory {
    @Volatile
    var startedAtMs: Long? = null
}

private fun revealAfterRecreate(): Float {
    val endedAt = WallpaperTransitionClock.endedAtMs ?: return 1f
    val now = nowMs()
    val started = RevealMemory.startedAtMs
    if (started == null || started < endedAt) return if (now - endedAt < RECREATE_WINDOW_MS) 0f else 1f
    return Motion.Reveal.transform(((now - started).toFloat() / Motion.REVEAL_MS).coerceIn(0f, 1f))
}

/** What is left of a picture change's reveal that already began; 0 when none is under way. */
private fun revealLeftMs(): Long {
    val endedAt = WallpaperTransitionClock.endedAtMs ?: return 0
    val started = RevealMemory.startedAtMs ?: return 0
    if (started < endedAt) return 0
    return (Motion.REVEAL_MS - (nowMs() - started)).coerceAtLeast(0)
}

private fun nowMs(): Long = System.nanoTime() / NANOS_PER_MS

private fun pauseLeftMs(): Long = leftOf(SETTLED_PAUSE_MS)

/** How much longer the cutout is waited for, counted from the same moment as the pause. */
private fun depthWaitLeftMs(): Long = leftOf(DEPTH_WAIT_MS)

private fun leftOf(spanMs: Long): Long {
    val endedAt = WallpaperTransitionClock.endedAtMs ?: return 0
    val sinceEnd = System.nanoTime() / NANOS_PER_MS - endedAt
    return (spanMs - sinceEnd).coerceAtLeast(0)
}

private const val NANOS_PER_MS = 1_000_000L

/** The new picture alone for a moment; 600 ms read as a standstill. */
private const val SETTLED_PAUSE_MS = 250L

private const val TURN_START_MS = 120L

private const val TURN_JUST_ENDED_MS = 500L

private const val SETTLE_FRAMES = 2

/** A change this recent whose reveal never began still owes one: the old activity went first. */
private const val RECREATE_WINDOW_MS = 3_000L

/** The longest the reveal waits for the cutout after a picture change, from the change's end. */
private const val DEPTH_WAIT_MS = 500L

/** After a turn the cutout of the other orientation's picture is usually cached; never waited on longer. */
private const val TURN_DEPTH_WAIT_MS = 150L
