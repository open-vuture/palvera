package com.openvuture.palvera.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

data class WidgetGestures(
    val onTap: () -> Unit,
    val onPickUp: () -> Unit,
    val onDrag: (Offset) -> Unit,
    val onDrop: () -> Unit,
    val onCancel: () -> Unit,
)

/** Tap and drag for a widget in one handler, editing only; a layer, since the widget eats touches. */
fun Modifier.widgetGestures(key: Any, gestures: WidgetGestures): Modifier =
    this.pointerInput(key) {
        val slop = viewConfiguration.touchSlop

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()

            var travel = Offset.Zero
            var carried = false
            var stillDown = true

            while (stillDown) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    if (carried) gestures.onCancel()
                    return@awaitEachGesture
                }

                val delta = change.positionChange()
                travel += delta
                stillDown = change.pressed

                if (!carried && travel.getDistance() > slop) {
                    carried = true
                    gestures.onPickUp()
                }
                if (!carried) continue

                // Consumed: the widget follows the finger, so home must not read it as a swipe.
                change.consume()
                if (change.pressed) gestures.onDrag(delta)
            }

            if (carried) gestures.onDrop() else gestures.onTap()
        }
    }
