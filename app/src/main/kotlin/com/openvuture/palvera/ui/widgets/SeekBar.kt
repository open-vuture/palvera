package com.openvuture.palvera.ui.widgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Thin progress bar, not a Slider; progress is read in draw, so nothing recomposes. */
@Composable
fun SeekBar(
    progress: State<Float>,
    accent: Color,
    track: Color,
    /** Null when the session will not seek; the bar is then an indicator. */
    onSeek: ((Float) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // Handlers are captured once, so values that change go through state.
    val currentSeek by rememberUpdatedState(onSeek)
    var dragged by remember { mutableFloatStateOf(NOT_DRAGGING) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(TOUCH_HEIGHT)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (currentSeek == null) return@awaitEachGesture

                    // One loop for tap and drag: two pointerInputs on one area race for the pointer stream.
                    dragged = (down.position.x / size.width).coerceIn(0f, 1f)
                    down.consume()

                    while (true) {
                        val change = awaitPointerEvent().changes
                            .firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break

                        dragged = (change.position.x / size.width).coerceIn(0f, 1f)
                        change.consume()
                    }

                    currentSeek?.invoke(dragged)
                    dragged = NOT_DRAGGING
                }
            },
    ) {
        val shown = dragged.takeIf { it >= 0f } ?: progress.value
        val barTop = (size.height - BAR_HEIGHT.toPx()) / 2f
        val barSize = Size(size.width, BAR_HEIGHT.toPx())
        val radius = CornerRadius(BAR_HEIGHT.toPx() / 2f)

        drawRoundRect(
            color = track,
            topLeft = Offset(0f, barTop),
            size = barSize,
            cornerRadius = radius,
        )
        drawRoundRect(
            color = accent,
            topLeft = Offset(0f, barTop),
            size = barSize.copy(width = size.width * shown.coerceIn(0f, 1f)),
            cornerRadius = radius,
        )
    }
}

/** A share is never negative, so one value can mean "the finger is not on it". */
private const val NOT_DRAGGING = -1f

/** The bar itself is thin; the row around it is what a finger has to land on. */
private val BAR_HEIGHT = 4.dp
private val TOUCH_HEIGHT = 24.dp
