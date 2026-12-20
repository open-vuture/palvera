package com.openvuture.palvera.ui.island

import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.ui.components.rememberFeedback
import com.openvuture.palvera.ui.theme.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How far the opened panel has been pushed up, shared by the input loop and the drawing layer. */
@Stable
internal class IslandSwipe {
    var offset by mutableFloatStateOf(0f)
    var height by mutableFloatStateOf(1f)
    private var settling: Job? = null

    fun settle(scope: CoroutineScope, target: Float, spec: AnimationSpec<Float>, then: () -> Unit = {}) {
        settling?.cancel()
        settling = scope.launch {
            animate(offset, target, animationSpec = spec) { value, _ -> offset = value }
            then()
        }
    }

    /** Also cancels a running leave; its panel is already gone. */
    fun reset() {
        settling?.cancel()
        offset = 0f
    }
}

/** One loop for tap and swipe: two loops on one area race; apply outside [islandSwipeLayer]. */
@Composable
internal fun Modifier.islandTouch(
    swipe: IslandSwipe,
    swipeKey: String?,
    /** Where the finger lifted, in the capsule's own coordinates. */
    onTap: (Offset) -> Unit,
    onSwipeAway: (String) -> Unit,
    canTurn: Boolean,
    /** Plus one for the next page (finger moved left), minus one for the previous. */
    onTurn: (Int) -> Unit,
): Modifier {
    val tap by rememberUpdatedState(onTap)
    val swipeAway by rememberUpdatedState(onSwipeAway)
    val turn by rememberUpdatedState(onTurn)
    val turnable by rememberUpdatedState(canTurn)
    val currentKey by rememberUpdatedState(swipeKey)
    val scope = rememberCoroutineScope()
    val feedback = rememberFeedback {}

    // The panel that was swiped is gone once this flips, so whatever shows next starts in place.
    LaunchedEffect(swipeKey) { if (swipeKey == null) swipe.reset() }

    return pointerInput(swipe) {
        val slop = viewConfiguration.touchSlop
        val turnDistance = TURN_DISTANCE.toPx()
        awaitEachGesture {
            val down = awaitFirstDown()
            val velocity = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            var travelY = 0f
            var travelX = 0f
            var turning = false
            var vertical = false
            var pastTurn = false
            var moved = false
            var draggedKey: String? = null
            var pastCommit = false

            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if (change.isConsumed && draggedKey == null) return@awaitEachGesture

                travelY += change.positionChange().y
                travelX += change.positionChange().x
                velocity.addPosition(change.uptimeMillis, change.position)
                swipe.height = size.height.toFloat().coerceAtLeast(1f)

                if (!change.pressed) {
                    val key = draggedKey
                    when {
                        turning -> {
                            val flungX = velocity.calculateVelocity().x
                            val step = when {
                                travelX <= -turnDistance || flungX < -FLING_PX_PER_SECOND -> 1
                                travelX >= turnDistance || flungX > FLING_PX_PER_SECOND -> -1
                                else -> 0
                            }
                            if (step != 0) {
                                feedback.gestureEnd()
                                turn(step)
                            }
                        }
                        key != null -> {
                            val flung = velocity.calculateVelocity().y < -FLING_PX_PER_SECOND
                            if (pastCommit || flung) {
                                swipe.settle(scope, -swipe.height, Motion.leaving()) {
                                    feedback.gestureEnd()
                                    swipeAway(key)
                                }
                            } else {
                                swipe.settle(scope, 0f, Motion.settle())
                            }
                        }
                        !moved -> tap(change.position)
                    }
                    return@awaitEachGesture
                }

                if ((change.position - down.position).getDistance() > slop) moved = true
                // Both latched once: a page turn never becomes a swipe up halfway, nor the other way round.
                if (!turning && -travelY > slop) vertical = true
                if (turnable && !turning && !vertical && kotlin.math.abs(travelX) > slop && kotlin.math.abs(travelX) > kotlin.math.abs(travelY)) {
                    turning = true
                    feedback.gestureStart()
                }
                if (turning) {
                    change.consume()
                    val past = kotlin.math.abs(travelX) >= turnDistance
                    if (past != pastTurn) {
                        pastTurn = past
                        feedback.threshold()
                    }
                    continue
                }
                if (draggedKey == null && -travelY > slop) {
                    draggedKey = currentKey ?: continue
                    feedback.gestureStart()
                }

                if (draggedKey != null) {
                    change.consume()
                    swipe.offset = travelY.coerceAtMost(0f)
                    val committed = -swipe.offset > swipe.height * DISMISS_SHARE
                    if (committed != pastCommit) {
                        pastCommit = committed
                        feedback.threshold()
                    }
                }
            }
        }
    }
}

/** Moves and fades the panel with the swipe. Goes before the capsule's background and border. */
internal fun Modifier.islandSwipeLayer(swipe: IslandSwipe): Modifier = graphicsLayer {
    translationY = swipe.offset
    alpha = 1f - (-swipe.offset / swipe.height).coerceIn(0f, 1f)
}

@Composable
internal fun rememberIslandSwipe(): IslandSwipe = remember { IslandSwipe() }

/** How far sideways a finger goes to turn a page. */
private val TURN_DISTANCE = 40.dp

/** How far up a released panel has to be to go rather than spring back. */
private const val DISMISS_SHARE = 1f / 3f

/** The style guide's flick threshold, the same as every other gesture in the launcher. */
private const val FLING_PX_PER_SECOND = 400f
