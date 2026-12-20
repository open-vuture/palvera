package com.openvuture.palvera.ui.home

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import com.openvuture.palvera.data.GestureBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SwipeEdge { Left, Right, Bottom, Top }

enum class SwipeCorner { TopLeft, TopRight, BottomLeft, BottomRight }

/** [strength] is read in the draw phase; a composition read recomposes home per frame. */
@Stable
class SwipeFeedbackState internal constructor(private val scope: CoroutineScope) {

    /** Null when nothing is being pulled. Changes twice per gesture, not per frame. */
    var edge: SwipeEdge? by mutableStateOf(null)
        private set

    /** A corner swipe's bubble; never set together with [edge]. */
    var corner: SwipeCorner? by mutableStateOf(null)
        private set

    /** Where the finger came down, so the edge bulges there; unspecified bulges mid-edge. */
    var at: Offset by mutableStateOf(Offset.Unspecified)
        private set

    var binding: GestureBinding by mutableStateOf(GestureBinding())
        private set

    /** How far through the gesture, 0 to 1. */
    var strength: Float by mutableFloatStateOf(0f)
        private set

    var tapAt: Offset? by mutableStateOf(null)
        private set

    var taps: Int by mutableIntStateOf(0)
        private set

    /** Fades with [strength] once the taps are over. */
    var tapStrength: Float by mutableFloatStateOf(0f)
        private set

    /** The second press is held: a large ring stands round the finger until it lifts. */
    var held: Boolean by mutableStateOf(false)
        private set

    /** 0 to 1 while the large ring grows out of the tap rings. */
    var holdGrow: Float by mutableFloatStateOf(0f)
        private set

    private var fading: Job? = null
    private var tapFading: Job? = null
    private var tapGeneration = 0

    /** A stale fade must not clear [edge], or it blanks the gesture started after it. */
    private var generation = 0

    fun begin(edge: SwipeEdge, at: Offset, binding: GestureBinding) {
        fading?.cancel()
        generation++
        this.edge = edge
        corner = null
        this.at = at
        this.binding = binding
        strength = 0f
    }

    fun beginCorner(corner: SwipeCorner, binding: GestureBinding) {
        fading?.cancel()
        generation++
        edge = null
        this.corner = corner
        this.binding = binding
        strength = 0f
    }

    fun drag(progress: Float) {
        if (edge != null || corner != null) strength = progress
    }

    /** Carries its own edge: the first stroke's glow has already cleared it. */
    fun countStroke(edge: SwipeEdge, count: Int, binding: GestureBinding) {
        // The first stroke is already being drawn by its own drag.
        if (count <= 1) return

        fading?.cancel()
        generation++
        this.edge = edge
        corner = null
        this.binding = binding
        strength = 1f
    }

    /** The dots clear themselves: a tap sequence has several possible ends. */
    fun countTap(position: Offset, count: Int) {
        tapFading?.cancel()
        val mine = ++tapGeneration
        tapAt = position
        taps = count
        tapStrength = 1f
        // A hold's fade cut short by this tap must not leave its large ring behind.
        held = false
        holdGrow = 0f

        tapFading = scope.launch {
            delay(TAP_HOLD_MS)
            animate(tapStrength, 0f, animationSpec = tween(TAP_FADE_MS)) { value, _ ->
                if (tapGeneration == mine) tapStrength = value
            }
            if (tapGeneration == mine) {
                tapAt = null
                taps = 0
            }
        }
    }

    /** Stays until [release]; a later call (the drag starting) keeps the ring as it is. */
    fun hold(position: Offset) {
        if (held) return
        tapFading?.cancel()
        val mine = ++tapGeneration
        tapAt = position
        taps = taps.coerceAtLeast(2)
        tapStrength = 1f
        held = true
        holdGrow = 0f
        tapFading = scope.launch {
            animate(0f, 1f, animationSpec = tween(HOLD_GROW_MS)) { value, _ ->
                if (tapGeneration == mine) holdGrow = value
            }
        }
    }

    /** The finger lifted or the drag ended: the rings fade as after a tap. */
    fun release() {
        if (!held) return
        held = false
        fadeTaps()
    }

    /** The counted press became something else: its rings go now, not after the hold for a third tap. */
    fun dropTaps() {
        if (held || tapAt == null) return
        fadeTaps()
    }

    private fun fadeTaps() {
        tapFading?.cancel()
        val mine = ++tapGeneration
        tapFading = scope.launch {
            animate(tapStrength, 0f, animationSpec = tween(TAP_FADE_MS)) { value, _ ->
                if (tapGeneration == mine) tapStrength = value
            }
            if (tapGeneration == mine) {
                tapAt = null
                taps = 0
                holdGrow = 0f
            }
        }
    }

    /** Fades out rather than snapping, within the style guide's 200 ms. */
    fun end() {
        if (edge == null && corner == null) return

        fading?.cancel()
        val mine = generation
        fading = scope.launch {
            animate(strength, 0f, animationSpec = tween(FADE_MS)) { value, _ ->
                if (generation == mine) strength = value
            }
            if (generation == mine) {
                edge = null
                corner = null
            }
        }
    }

    /** Nothing is being pulled: the pointer loop restarted, or the screen went away. */
    fun reset() {
        fading?.cancel()
        tapFading?.cancel()
        generation++
        tapGeneration++
        edge = null
        corner = null
        strength = 0f
        tapAt = null
        taps = 0
        tapStrength = 0f
        held = false
        holdGrow = 0f
    }

    private companion object {
        const val FADE_MS = 160

        /** Longer than the edge's: the dots are the whole of the answer, not a hint beside it. */
        const val TAP_FADE_MS = 260

        /** How long the count stands still before it fades, so a third tap can still arrive. */
        const val TAP_HOLD_MS = 420L

        /** Grows within the style guide's 200 ms, so it is there before the thumb starts to move. */
        const val HOLD_GROW_MS = 160
    }
}

@Composable
fun rememberSwipeFeedbackState(): SwipeFeedbackState {
    val scope = rememberCoroutineScope()
    return remember(scope) { SwipeFeedbackState(scope) }
}

/** A composition local: writer (activity) and reader (layout) sit at opposite tree ends. */
val LocalSwipeFeedback = staticCompositionLocalOf<SwipeFeedbackState> {
    error("No SwipeFeedbackState provided. HomeActivity provides it.")
}
