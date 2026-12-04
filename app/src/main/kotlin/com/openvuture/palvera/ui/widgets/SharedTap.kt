package com.openvuture.palvera.ui.widgets

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import com.openvuture.palvera.R
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/** Outside the home gesture area nothing waits for a second tap. */
val LocalHomeRepeatTap = staticCompositionLocalOf { false }

/** Tap that leaves the press unconsumed for the home screen; fires after the double-tap window. */
@Composable
fun Modifier.sharedTap(label: String, onTap: (() -> Unit)?, onDoubleTap: (() -> Unit)? = null): Modifier {
    val waitsForRepeat = LocalHomeRepeatTap.current
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val ownsDoubleTap = onDoubleTap != null
    val doubleTapLabel = stringResource(R.string.widget_interaction_double_tap)

    return this
        .pointerInput(waitsForRepeat, ownsDoubleTap) {
            awaitEachGesture {
                val down = awaitFirstDown()
                // A flick can lift before the home loop consumes it, so travel is checked here.
                val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    liftedWithoutTravel(down.id, viewConfiguration.touchSlop, consumeLift = ownsDoubleTap)
                } ?: false
                if (!lifted) return@awaitEachGesture

                if (ownsDoubleTap) {
                    when (secondPress()) {
                        SecondPress.None -> currentOnTap?.invoke()
                        // A third press inside the window is part of this double, not a new tap.
                        SecondPress.Tap -> {
                            currentOnDoubleTap?.invoke()
                            swallowedRepeats()
                        }
                        // A swipe or a hold: the home screen's, and neither tap fires.
                        SecondPress.Other -> Unit
                    }
                    return@awaitEachGesture
                }
                // Every press in the window belongs to the home repeat tap, so it is swallowed.
                if (waitsForRepeat && swallowedRepeats()) return@awaitEachGesture
                currentOnTap?.invoke()
            }
        }
        // A raw pointer loop carries no semantics; without this TalkBack cannot activate it.
        .semantics {
            role = Role.Button
            if (onTap != null) {
                onClick(label = label) {
                    currentOnTap?.invoke()
                    true
                }
            }
            if (onDoubleTap != null) {
                customActions = listOf(
                    CustomAccessibilityAction(doubleTapLabel) {
                        currentOnDoubleTap?.invoke()
                        true
                    },
                )
            }
        }
}

private enum class SecondPress { None, Tap, Other }

/** Second press inside the window; only a clean tap's lift is consumed, the rest left to home. */
private suspend fun AwaitPointerEventScope.secondPress(): SecondPress {
    val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
        awaitFirstDown(requireUnconsumed = false)
    } ?: return SecondPress.None
    val tapped = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        liftedWithoutTravel(second.id, viewConfiguration.touchSlop, consumeLift = true)
    } ?: false
    return if (tapped) SecondPress.Tap else SecondPress.Other
}

/** Whether the press lifted inside the slop with nothing consuming it on the way. */
private suspend fun AwaitPointerEventScope.liftedWithoutTravel(
    pointer: PointerId,
    slop: Float,
    consumeLift: Boolean = false,
): Boolean {
    var travel = Offset.Zero
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == pointer } ?: return false
        if (change.isConsumed) return false
        travel += change.positionChange()
        if (travel.getDistance() > slop) return false
        if (!change.pressed) {
            if (consumeLift) change.consume()
            return true
        }
    }
}

/** Waits out further presses that each start inside the double-tap window. True if any came. */
private suspend fun AwaitPointerEventScope.swallowedRepeats(): Boolean {
    var any = false
    while (true) {
        withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
            awaitFirstDown(requireUnconsumed = false)
        } ?: return any
        any = true
        do {
            val event = awaitPointerEvent()
        } while (event.changes.any { it.pressed })
    }
}
