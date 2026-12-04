package com.openvuture.palvera.ui.components

import android.content.res.Configuration
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import com.openvuture.palvera.launcher.live.TurnAngle
import com.openvuture.palvera.ui.theme.Motion
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeoutOrNull

/** While an overlay is open the picture is not levelled; its content fades aside instead. */
@Composable
fun ReportSheetOpen(name: String, open: Boolean) {
    DisposableEffect(name, open) {
        TurnAngle.setSheetOpen(name, open)
        onDispose { TurnAngle.setSheetOpen(name, false) }
    }
}

/** Provided at the root from [rememberOverlayTurnAlpha]; overlays pass it to [fadesOnTurn]. */
val LocalOverlayTurnAlpha = staticCompositionLocalOf<State<Float>> { mutableStateOf(1f) }

/** Follows the hand's lean; a fixed 300 ms fade read as a jump. The veil never fades. */
@Composable
fun rememberOverlayTurnAlpha(): State<Float> {
    val alpha = remember { mutableFloatStateOf(1f) }
    val orientation by rememberUpdatedState(LocalConfiguration.current.orientation)
    var shownOrientation by remember { mutableIntStateOf(orientation) }
    var cameInAfterSwitch by remember { mutableStateOf(false) }
    var leavesThisLayout by remember { mutableStateOf(false) }
    // Read in a flow: in composition it recomposed the home screen 50 times a second.
    LaunchedEffect(Unit) {
        combine(snapshotFlow { orientation }, TurnAngle.sheetLeavingFrom, TurnAngle.sheetFade) { shown, from, fade ->
            // Leaving counts only for the layout it began in.
            val leaving = from != null && (from == 0f) == (shown == Configuration.ORIENTATION_PORTRAIT)
            Triple(shown, leaving, if (leaving) 1f - fade else 1f)
        }.distinctUntilChanged().collectLatest { (shown, leaving, handTarget) ->
            leavesThisLayout = leaving
            if (shown != shownOrientation) {
                shownOrientation = shown
                // A switch the hand outran: hidden from the new layout's first frame, then faded in.
                val outran = alpha.floatValue >= 1f && TurnAngle.openSheets.value.isNotEmpty()
                if (outran) alpha.floatValue = 0f
                if (alpha.floatValue < 1f) {
                    cameInAfterSwitch = true
                    // Starting the fade at the switch made it pop during the turned layout's frames.
                    TurnAngle.trace { "overlay: new layout $shown, alpha ${alpha.floatValue}" }
                    awaitSteadyFrames()
                    TurnAngle.trace { "overlay: fade in starts" }
                    // A hand that outran the engine turned quickly.
                    val spec = Motion.turnFadeIn<Float>(if (outran) Float.MAX_VALUE else TurnAngle.sheetTurnSpeed.value)
                    animate(alpha.floatValue, 1f, animationSpec = spec) { value, _ -> alpha.floatValue = value }
                    TurnAngle.trace { "overlay: fade in done" }
                    cameInAfterSwitch = false
                }
                return@collectLatest
            }
            // Wait hidden until this layout has turned, or content shows at 20 % too early.
            val switchedTo = TurnAngle.keptUpright.value
            if (!leaving && switchedTo != null && (switchedTo == 0f) != (shown == Configuration.ORIENTATION_PORTRAIT)) return@collectLatest
            // A new lean, or the hand moving: the content follows it from wherever it stands.
            cameInAfterSwitch = false
            if (handTarget > 0f) TurnAngle.setOverlayHidden(false)
            followHand(alpha, handTarget)
            // Only now may the display switch: it cuts between two empty veils.
            if (handTarget == 0f) {
                TurnAngle.trace { "overlay: hidden" }
                TurnAngle.setOverlayHidden(true)
            }
        }
    }
    // The painting under the overlay crosses orientations on this (TurnAngle.overlayMix).
    LaunchedEffect(Unit) {
        snapshotFlow {
            val shown = alpha.floatValue
            when {
                // A new lean wins over the end of the last turn's fade in.
                leavesThisLayout -> (1f - shown) / 2f
                cameInAfterSwitch -> (1f + shown) / 2f
                shown < 1f -> (1f - shown) / 2f
                else -> null
            }
        }.collect(TurnAngle::setOverlayMix)
    }
    // Gone mid-fade, a mix left standing would start the next turn's painting partly crossed.
    DisposableEffect(Unit) { onDispose { TurnAngle.setOverlayMix(null) } }
    // Draw phase read, so a turned layout shows nothing instead of one full frame.
    return remember {
        derivedStateOf {
            if (orientation != shownOrientation && TurnAngle.openSheets.value.isNotEmpty()) 0f else alpha.floatValue
        }
    }
}

/** Restarted per target with nothing carried over, so it never jolts. */
private suspend fun followHand(alpha: MutableFloatState, target: Float) {
    var last = 0L
    while (abs(target - alpha.floatValue) > FOLLOW_SNAP) {
        val now = withFrameNanos { it }
        // A nominal first frame: a zero first step left content standing while the hand moved.
        val seconds = if (last == 0L) FIRST_STEP_SECONDS else ((now - last) / NANOS_PER_SECOND).coerceAtMost(MAX_FOLLOW_STEP_SECONDS)
        last = now
        val gap = target - alpha.floatValue
        // MIN_FOLLOW_SPEED: easing alone took 345 ms for the last third after the hand finished.
        val step = maxOf(abs(gap) * (1f - exp(-FOLLOW_RATE * seconds)), MIN_FOLLOW_SPEED * seconds)
        alpha.floatValue = if (step >= abs(gap)) target else alpha.floatValue + step * sign(gap)
    }
    alpha.floatValue = target
}

/** The content of an open overlay, not its veil: fades aside by [turnAlpha] while the phone turns. */
fun Modifier.fadesOnTurn(turnAlpha: State<Float>): Modifier = graphicsLayer { alpha = turnAlpha.value }

/** Fixed frame counts fail where the new layout takes several long frames. */
private suspend fun awaitSteadyFrames() {
    withTimeoutOrNull(SETTLE_LIMIT_MS) {
        var last = withFrameNanos { it }
        var steady = 0
        while (steady < STEADY_FRAMES) {
            val now = withFrameNanos { it }
            steady = if (now - last < STEADY_FRAME_NANOS) steady + 1 else 0
            last = now
        }
    }
}

private const val STEADY_FRAMES = 2

/** Above a 60 Hz frame and a half: a frame that took longer was still laying out. */
private const val STEADY_FRAME_NANOS = 25_000_000L
/** Short: every frame waited here is a frame of empty veil after the switch. */
private const val SETTLE_LIMIT_MS = 60L

/** Per second: about two thirds of the gap closed in 70 ms. */
private const val FOLLOW_RATE = 14f
private const val FOLLOW_SNAP = 0.01f

/** Alpha per second: a full fade in at most 170 ms once the hand stands still. */
private const val MIN_FOLLOW_SPEED = 6f
private const val MAX_FOLLOW_STEP_SECONDS = 0.05f
private const val FIRST_STEP_SECONDS = 1f / 60f
private const val NANOS_PER_SECOND = 1_000_000_000f
