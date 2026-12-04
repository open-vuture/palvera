package com.openvuture.palvera.ui.menu

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.openvuture.palvera.ui.home.HomeGesture
import com.openvuture.palvera.ui.theme.GestureMetrics
import kotlin.math.abs

/** Plain tap always toggles the menu; other gestures are only recognised when bound. */
data class CornerButtonGestureConfig(
    val doubleTap: Boolean = false,
    val tripleTap: Boolean = false,
    val hold: Boolean = false,
    val swipeVertical: Boolean = false,
    val swipeHorizontal: Boolean = false,
) {
    /** A single tap has to wait out the double-tap window only when a repeat does something. */
    val waitsForRepeat: Boolean get() = doubleTap || tripleTap

    companion object {
        val None = CornerButtonGestureConfig()
    }
}

/** One loop: two handlers fight over one stream; unbound swipes are left to the home loop. */
internal fun Modifier.cornerButtonGestures(
    config: CornerButtonGestureConfig,
    interactionSource: MutableInteractionSource,
    onTap: () -> Unit,
    onGesture: (HomeGesture) -> Unit,
): Modifier = pointerInput(config) {
    val slop = viewConfiguration.touchSlop
    val swipeTravel = GestureMetrics.buttonSwipeTravel.toPx()

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        val tapped = pressed(down, interactionSource) { followPress(down, config, slop, swipeTravel, onGesture) }
        if (!tapped) return@awaitEachGesture

        if (!config.waitsForRepeat) {
            onTap()
            return@awaitEachGesture
        }
        // A press that is not the next tap settles what came before it at once, not on its lift.
        if (!awaitRepeatTap(slop, interactionSource, onNotATap = onTap)) return@awaitEachGesture
        if (!config.tripleTap) {
            onGesture(HomeGesture.ButtonDoubleTap)
            return@awaitEachGesture
        }
        val third = awaitRepeatTap(slop, interactionSource) { onGesture(HomeGesture.ButtonDoubleTap) }
        if (third) onGesture(HomeGesture.ButtonTripleTap)
    }
}

private enum class PressOutcome { Tapped, Swiping, HandedOff, Lost }

/** Returns whether the first press was a tap. */
private suspend fun AwaitPointerEventScope.followPress(
    down: PointerInputChange,
    config: CornerButtonGestureConfig,
    slop: Float,
    swipeTravel: Float,
    onGesture: (HomeGesture) -> Unit,
): Boolean {
    var travel = Offset.Zero
    val track: suspend AwaitPointerEventScope.() -> PressOutcome = {
        settle(down, slop, claims = { sideways -> if (sideways) config.swipeHorizontal else config.swipeVertical }) {
            travel = it
        }
    }
    // Unbound, a long press stays a press: lifted, it is a tap, as it was with `clickable`.
    val outcome = if (config.hold) {
        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis, track)
    } else {
        track()
    }

    when (outcome) {
        // Fired on lift: a binding that removes the button would leave the home loop reading drift.
        null -> {
            consumeUntilUp(down)
            onGesture(HomeGesture.ButtonHold)
        }
        PressOutcome.Swiping -> followSwipe(down, travel, swipeTravel, onGesture)
        PressOutcome.Tapped -> return true
        PressOutcome.HandedOff, PressOutcome.Lost -> Unit
    }
    return false
}

/** A claimed move past slop is consumed in the deciding event, so the home loop never drags. */
private suspend fun AwaitPointerEventScope.settle(
    down: PointerInputChange,
    slop: Float,
    claims: (sideways: Boolean) -> Boolean,
    onTravel: (Offset) -> Unit,
): PressOutcome {
    var travel = Offset.Zero
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return PressOutcome.Lost
        if (!change.pressed) {
            change.consume()
            return PressOutcome.Tapped
        }
        if (change.isConsumed) return PressOutcome.Lost
        travel += change.positionChange()
        onTravel(travel)
        if (travel.getDistance() <= slop) continue

        if (!claims(abs(travel.x) > abs(travel.y))) return PressOutcome.HandedOff
        change.consume()
        return PressOutcome.Swiping
    }
}

/** Fires once the swipe has travelled far enough along the axis it started on, either way. */
private suspend fun AwaitPointerEventScope.followSwipe(
    down: PointerInputChange,
    startTravel: Offset,
    swipeTravel: Float,
    onGesture: (HomeGesture) -> Unit,
) {
    val sideways = abs(startTravel.x) > abs(startTravel.y)
    val gesture = if (sideways) HomeGesture.ButtonSwipeHorizontal else HomeGesture.ButtonSwipeVertical
    var travel = startTravel
    var fired = false
    while (true) {
        if (!fired && abs(if (sideways) travel.x else travel.y) >= swipeTravel) {
            fired = true
            onGesture(gesture)
        }
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return
        travel += change.positionChange()
        change.consume()
        if (!change.pressed) return
    }
}

/** A press that is not a tap is swallowed whole so it never becomes half a home-screen drag. */
private suspend fun AwaitPointerEventScope.awaitRepeatTap(
    slop: Float,
    interactionSource: MutableInteractionSource,
    onNotATap: () -> Unit,
): Boolean {
    val down = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
        awaitFirstDown(requireUnconsumed = false)
    }
    if (down == null) {
        onNotATap()
        return false
    }
    down.consume()

    return pressed(down, interactionSource) {
        val tapped = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            settle(down, slop, claims = { true }) {} == PressOutcome.Tapped
        } ?: false
        if (!tapped) {
            onNotATap()
            consumeUntilUp(down)
        }
        tapped
    }
}

/** Shows the press while [follow] runs: released for a tap, cancelled for anything else. */
private suspend fun AwaitPointerEventScope.pressed(
    down: PointerInputChange,
    interactionSource: MutableInteractionSource,
    follow: suspend AwaitPointerEventScope.() -> Boolean,
): Boolean {
    val press = PressInteraction.Press(down.position)
    interactionSource.tryEmit(press)
    var tapped = false
    // finally: the loop restarts mid-press on key change, and an unreleased press holds the ripple.
    try {
        tapped = follow()
    } finally {
        interactionSource.tryEmit(if (tapped) PressInteraction.Release(press) else PressInteraction.Cancel(press))
    }
    return tapped
}

private suspend fun AwaitPointerEventScope.consumeUntilUp(down: PointerInputChange) {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return
        change.consume()
        if (!change.pressed) return
    }
}
