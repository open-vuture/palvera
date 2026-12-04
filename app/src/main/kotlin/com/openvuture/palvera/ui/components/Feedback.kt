package com.openvuture.palvera.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

/** Every action gives a message or haptic; gestures get three ticks: start, commit, land. */
@Immutable
class Feedback(
    private val showMessage: (String) -> Unit,
    private val vibrate: (Haptic) -> Unit,
) {
    fun confirm(message: String) {
        vibrate(Haptic.Confirm)
        showMessage(message)
    }

    /** Something did not work. Same channel, because a silent failure is the worst case. */
    fun fail(message: String) {
        vibrate(Haptic.Confirm)
        showMessage(message)
    }

    /** A gesture was recognised and whatever it drives has started moving. */
    fun gestureStart() = vibrate(Haptic.GestureStart)

    /** The gesture reached the point where releasing completes it, or fell back below it. */
    fun threshold() = vibrate(Haptic.Tick)

    fun gestureEnd() = vibrate(Haptic.GestureEnd)

    /** An icon was picked up, or a mode changed under the finger. */
    fun tick() = vibrate(Haptic.PickUp)

    /** A turning deck locked into the next picture, or a counted stroke or tap: the firm click. */
    fun detent() = vibrate(Haptic.Detent)
}

/** The haptics this project uses, named by what they mean rather than by their constant. */
enum class Haptic { GestureStart, GestureEnd, Tick, PickUp, Confirm, Detent }

val LocalFeedback = staticCompositionLocalOf<Feedback> {
    error("No Feedback provided. HomeActivity provides it.")
}

/** Uses the View: LocalHapticFeedback offers too few and too weak steps for gestures. */
@Composable
fun rememberFeedback(showMessage: (String) -> Unit): Feedback {
    val view = LocalView.current

    return remember(view, showMessage) {
        Feedback(
            showMessage = showMessage,
            vibrate = { haptic ->
                // IGNORE_VIEW_SETTING not used: a user who turned haptics off meant it.
                view.performHapticFeedback(haptic.constant())
            },
        )
    }
}

/** The CONFIRM check stays inline so lint sees the compile-time constants. */
private fun Haptic.constant(): Int = when (this) {
    // GESTURE_START and CLOCK_TICK are too faint mid-swipe.
    Haptic.GestureStart -> HapticFeedbackConstants.VIRTUAL_KEY

    // The gesture fired: the platform's "confirm", a clear double pulse, not GESTURE_END's faint one.
    Haptic.GestureEnd ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }

    Haptic.Tick -> HapticFeedbackConstants.VIRTUAL_KEY
    Haptic.PickUp -> HapticFeedbackConstants.LONG_PRESS
    Haptic.Confirm -> HapticFeedbackConstants.CONTEXT_CLICK

    // Firmest short click without the VIBRATE permission; CLOCK_TICK is too faint.
    Haptic.Detent -> HapticFeedbackConstants.VIRTUAL_KEY
}
