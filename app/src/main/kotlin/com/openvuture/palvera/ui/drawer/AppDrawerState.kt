package com.openvuture.palvera.ui.drawer

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import com.openvuture.palvera.ui.theme.DrawerMetrics
import com.openvuture.palvera.ui.theme.GestureMetrics
import com.openvuture.palvera.ui.theme.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Read [progress] only in layout/draw lambdas; a composition read recomposes every icon per frame. */
@Stable
class AppDrawerState internal constructor(private val scope: CoroutineScope) {

    /** 0 is closed, 1 is fully out. */
    var progress: Float by mutableFloatStateOf(0f)
        private set

    private var settling: Job? = null

    private val visible = derivedStateOf { progress > 0f }

    /** Derived, so composition reads recompose once per open/close, not per drag frame. */
    val isVisible: Boolean get() = visible.value

    private val open = derivedStateOf { progress >= 1f }

    /** Fully out; [isVisible] is true from the first pixel, too early for e.g. raising the keyboard. */
    val isOpen: Boolean get() = open.value

    /** Zero until the first layout pass; every conversion guards against it. */
    var travelPx: Float = 0f
        internal set

    private var settlingOpen = false

    fun open() = settle(open = true)

    fun close() = settle(open = false)

    /** Puts the drawer exactly where the finger is. Synchronous: this runs per pointer event. */
    fun dragTo(value: Float) {
        settling?.cancel()
        settling = null
        progress = value.coerceIn(0f, 1f)
    }

    /** Delta is subtracted: screen y grows down, the drawer grows up. */
    fun dragBy(deltaPx: Float) {
        if (travelPx <= 0f) return
        dragTo(progress - deltaPx / travelPx)
    }

    /** [velocityPxPerSecond] keeps a flick's speed; sign flipped because the panel grows upward. */
    fun settle(open: Boolean, velocityPxPerSecond: Float = 0f) {
        if (settling?.isActive == true && settlingOpen == open) return

        settling?.cancel()
        settlingOpen = open

        val progressPerSecond = if (travelPx > 0f) -velocityPxPerSecond / travelPx else 0f
        settling = scope.launch {
            animate(
                initialValue = progress,
                targetValue = if (open) 1f else 0f,
                initialVelocity = progressPerSecond,
                animationSpec = Motion.settle(),
            ) { value, _ ->
                // A spring can overshoot; above 1 the panel lifts off the top and shows wallpaper.
                progress = value.coerceIn(0f, 1f)
            }
        }
    }

    /** Low threshold on purpose: a gesture should not require dragging half the way by hand. */
    fun settleFromDrag(
        flungOpen: Boolean,
        flungClosed: Boolean,
        velocityPxPerSecond: Float = 0f,
    ) {
        val open = when {
            flungOpen -> true
            flungClosed -> false
            else -> progress >= DrawerMetrics.SETTLE_FRACTION
        }
        settle(open, velocityPxPerSecond)
    }
}

@Composable
fun rememberAppDrawerState(): AppDrawerState {
    val scope = rememberCoroutineScope()
    return remember(scope) { AppDrawerState(scope) }
}

/** Grid scrolls first, only leftovers move the drawer, so one drag scrolls to top then closes. */
fun Modifier.drawerNestedScroll(state: AppDrawerState): Modifier =
    this.nestedScroll(drawerNestedScrollConnection(state))

/** Only a finger moves the panel: SideEffect leftovers restarted the settle and made it stall. */
internal fun drawerNestedScrollConnection(state: AppDrawerState): NestedScrollConnection =
    object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero

            // Re-open first, or the grid and the drawer interleave and neither completes.
            if (available.y >= 0f || state.progress >= 1f) return Offset.Zero

            state.dragBy(available.y)
            return Offset(0f, available.y)
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            if (available.y <= 0f) return Offset.Zero

            state.dragBy(available.y)
            return Offset(0f, available.y)
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            // A fully open drawer lets the grid fling; leftovers come back in onPostFling.
            if (state.progress >= 1f) return Velocity.Zero

            state.settleFromDrag(
                flungOpen = available.y <= -GestureMetrics.FLING_VELOCITY,
                flungClosed = available.y >= GestureMetrics.FLING_VELOCITY,
                velocityPxPerSecond = available.y,
            )
            return available
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            // Only velocity the grid could not spend reaches the drawer, keeping this off the scroll path.
            if (available.y < GestureMetrics.FLING_VELOCITY) return Velocity.Zero

            state.close()
            return available
        }
    }
