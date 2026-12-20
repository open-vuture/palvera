package com.openvuture.palvera.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.openvuture.palvera.ui.theme.GestureMetrics
import kotlin.math.abs

/** What the user did on empty space or on the corner button. Reassignable actions map onto these. */
enum class HomeGesture {
    SwipeUp,
    SwipeDown,

    /** Starts in a band inside the left screen edge, clear of the system back gesture. */
    EdgeSwipeLeft,
    EdgeSwipeRight,

    /** Two edge swipes on the same side, inside [GestureMetrics.DOUBLE_SWIPE_WINDOW_MS]. */
    DoubleEdgeSwipeLeft,
    DoubleEdgeSwipeRight,
    DoubleTap,

    /** Three taps on empty space, each inside the double-tap window of the one before. */
    TripleTap,

    CutoutTap,
    LongPress,

    /** A double tap whose second tap stays down and drags; the direction is decided once. */
    DoubleTapDragUp,
    DoubleTapDragDown,
    DoubleTapDragLeft,
    DoubleTapDragRight,

    /** A diagonal swipe that starts in a corner square and heads into the screen. */
    CornerTopLeft,
    CornerTopRight,
    CornerBottomLeft,
    CornerBottomRight,

    // On the closed corner button, recognised by its own loop (`ui/menu/CornerButtonGestures.kt`).
    ButtonDoubleTap,
    ButtonTripleTap,
    ButtonHold,
    ButtonSwipeVertical,
    ButtonSwipeHorizontal,
}

/** Drags are reported live so the app list follows the finger instead of arriving afterwards. */
sealed interface HomeGestureEvent {
    /** [at] is where the finger came down: the edge bulges there. */
    data class DragStart(val gesture: HomeGesture, val at: Offset = Offset.Unspecified) : HomeGestureEvent

    /** [progress] is 0 at the touch-down point and 1 at a full-travel drag. */
    data class Drag(val gesture: HomeGesture, val progress: Float) : HomeGestureEvent

    data class DragEnd(
        val gesture: HomeGesture,
        val progress: Float,
        val flung: Boolean,
        /** Pulled past the threshold and pushed back under it: a cancel, even when flicked at the end. */
        val retreated: Boolean = false,
    ) : HomeGestureEvent {
        val committed: Boolean get() = !retreated && (flung || progress >= GestureMetrics.COMMIT_FRACTION)
    }

    /** Apart from [DragEnd]: the glow stops at lift, while a held-back edge-swipe end is still pending. */
    data class DragRelease(val gesture: HomeGesture) : HomeGestureEvent

    /** Live stroke count even while the end is held back; never held back and never replayed. */
    data class StrokeCounted(val gesture: HomeGesture, val count: Int) : HomeGestureEvent

    /** Sent when the press comes down, so a repeat is felt at once, not only on lift. */
    data class TapCounted(val position: Offset, val count: Int) : HomeGestureEvent

    /** The second press of a double tap is held still: a drag may follow. [HoldReleased] ends it. */
    data class HoldArmed(val position: Offset) : HomeGestureEvent
    data object HoldReleased : HomeGestureEvent

    /** The counted press became something else (a swipe, a long press): its rings fade at once. */
    data object TapsDropped : HomeGestureEvent

    data class Fired(val gesture: HomeGesture) : HomeGestureEvent

    /** A double tap and drag: [travel] is the whole way from where the second tap came down. */
    data class HoldDragStart(val gesture: HomeGesture, val at: Offset) : HomeGestureEvent
    data class HoldDrag(val gesture: HomeGesture, val travel: Offset) : HomeGestureEvent

    /** Also sent when the loop is cut off, then not [lifted]: a lock or app must not fire on a cancel. */
    data class HoldDragEnd(val gesture: HomeGesture, val lifted: Boolean) : HomeGestureEvent
}

/** Distances in pixels, because a pointer handler has no density. */
data class HomeGestureConfig(
    /** Width of the area the gestures are recognised in, which locates the edge bands. */
    val widthPx: Float,
    /** Full travel of a vertical drag, normally the height the app list moves through. */
    val verticalTravelPx: Float,
    /** Full travel of an edge swipe. Shorter than the width: nobody swipes across a phone. */
    val edgeTravelPx: Float,
    val edgeBandPx: Float,
    /** The system back-gesture inset; the edge band starts outside it. */
    val edgeExclusionPx: Float,
    /** The camera cutout in this layout's coordinates, or null on a device without one. */
    val cutout: Rect?,
    /** Known here so single swipes only wait for a possible second one on a side with a double bound. */
    val doubleEdgeLeft: Boolean = false,
    val doubleEdgeRight: Boolean = false,
    /** Known here so a double tap only waits for a third when a triple is bound. */
    val tripleTap: Boolean = false,
    /** Above this line the system's notification pull-down takes the same stroke. */
    val swipeDownTopPx: Float = 0f,
    /** Below this line gesture navigation's swipe home takes the same stroke. */
    val swipeUpBottomPx: Float = Float.POSITIVE_INFINITY,
    /** Bound double tap drags; any other direction stays a plain swipe after a tap. */
    val holdDrags: Set<HomeGesture> = emptySet(),
    val heightPx: Float = 0f,
    /** Side of the square in each corner a corner swipe starts in, inside the system gesture insets. */
    val cornerSizePx: Float = 0f,
    /** Top and bottom system gesture insets: the shade and the assistant's corner swipe live there. */
    val cornerTopInsetPx: Float = 0f,
    val cornerBottomInsetPx: Float = 0f,
    /** A stroke from a bound corner is only judged after this much travel; at the touch slop its angle is noise. */
    val cornerDecidePx: Float = 0f,
    val corners: Set<HomeGesture> = emptySet(),
)

internal fun HomeGestureConfig.awaitsSecondSwipe(gesture: HomeGesture): Boolean = when (gesture) {
    HomeGesture.EdgeSwipeLeft -> doubleEdgeLeft
    HomeGesture.EdgeSwipeRight -> doubleEdgeRight
    else -> false
}

internal fun doubleFormOf(gesture: HomeGesture): HomeGesture? = when (gesture) {
    HomeGesture.EdgeSwipeLeft -> HomeGesture.DoubleEdgeSwipeLeft
    HomeGesture.EdgeSwipeRight -> HomeGesture.DoubleEdgeSwipeRight
    else -> null
}

/** All home gestures in one pointer loop with one priority order; two stacked detectors raced. */
fun Modifier.homeGestures(
    config: HomeGestureConfig,
    onEvent: (HomeGestureEvent) -> Unit,
): Modifier = this.pointerInput(config) {
    val slop = viewConfiguration.touchSlop

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val velocity = VelocityTracker()
        velocity.addPosition(down.uptimeMillis, down.position)

        var travel = Offset.Zero
        var stillDown = true
        var taken = false

        // Phase 1: long press, but only while the finger has not wandered.
        val longPressed = try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) {
                while (stillDown && travel.getDistance() <= slop) {
                    val change = awaitPointerEvent().changes
                        .firstOrNull { it.id == down.id } ?: break
                    // A consumed move reports no travel; read naively it looks like a finger held still.
                    if (change.isConsumed) {
                        taken = true
                        break
                    }
                    travel += change.positionChange()
                    velocity.addPosition(change.uptimeMillis, change.position)
                    stillDown = change.pressed
                }
            }
            false
        } catch (_: PointerEventTimeoutCancellationException) {
            travel.getDistance() <= slop
        }

        // A press consumed by an icon or claimed by another handler belongs to that handler.
        if (taken) return@awaitEachGesture

        if (down.isConsumed) {
            val claimed = followDrag(down, travel, stillDown, velocity, config, onEvent)
            claimed.end?.let { end -> reportDrag(end, config, onEvent) }
            return@awaitEachGesture
        }

        if (longPressed) {
            onEvent(HomeGestureEvent.Fired(HomeGesture.LongPress))
            return@awaitEachGesture
        }

        // Direction is decided once: a curving swipe must not switch to another gesture halfway.
        val dragged = followDrag(down, travel, stillDown, velocity, config, onEvent)
        dragged.end?.let { end -> reportDrag(end, config, onEvent) }
        if (dragged.recognised) return@awaitEachGesture
        if (dragged.travel.getDistance() > slop) return@awaitEachGesture

        // The camera takes a double tap (user, 2026-12-19): both taps on the cutout, a single one does nothing.
        config.cutout?.takeIf { it.contains(down.position) }?.let { cutout ->
            onEvent(HomeGestureEvent.TapCounted(down.position, 1))
            val second = awaitRepeatTap(config, onEvent, count = 2) ?: return@awaitEachGesture
            if (cutout.contains(second)) onEvent(HomeGestureEvent.Fired(HomeGesture.CutoutTap))
            return@awaitEachGesture
        }

        // Tap count starts at the first tap so the count shows before the bound action fires.
        onEvent(HomeGestureEvent.TapCounted(down.position, 1))

        awaitRepeatTap(config, onEvent, count = 2, mayHoldDrag = true) ?: return@awaitEachGesture

        if (!config.tripleTap) {
            onEvent(HomeGestureEvent.Fired(HomeGesture.DoubleTap))
            return@awaitEachGesture
        }

        // Only wait for a third tap when one is bound; a non-tap third press settles the double first.
        var doubleSettled = false
        val third = awaitRepeatTap(config, onEvent, count = 3) {
            doubleSettled = true
            onEvent(HomeGestureEvent.Fired(HomeGesture.DoubleTap))
        }
        if (third != null) {
            onEvent(HomeGestureEvent.Fired(HomeGesture.TripleTap))
        } else if (!doubleSettled) {
            onEvent(HomeGestureEvent.Fired(HomeGesture.DoubleTap))
        }
    }
}

/** Next tap within the double-tap window; a press counts only once it lifts without travel. */
private suspend fun AwaitPointerEventScope.awaitRepeatTap(
    config: HomeGestureConfig,
    onEvent: (HomeGestureEvent) -> Unit,
    count: Int,
    mayHoldDrag: Boolean = false,
    onNotATap: () -> Unit = {},
): Offset? {
    val down = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
        awaitFirstDown(requireUnconsumed = false)
    } ?: return null
    // A press a child took (an app icon) is no repeat: no count, no hold.
    val free = !down.isConsumed
    if (free) onEvent(HomeGestureEvent.TapCounted(down.position, count))

    val slop = viewConfiguration.touchSlop
    val velocity = VelocityTracker()
    velocity.addPosition(down.uptimeMillis, down.position)
    val press = PressTrack()
    // With double tap and drag bound, a second press that pauses before moving is still that drag, never a long press into editing.
    val waitsForHoldDrag = mayHoldDrag && config.holdDrags.isNotEmpty()
    var armed = false
    var holdEnded = false
    // Every way out but the hold drag ends the hold, a cancelled pointer loop included; the drag ends it with HoldDragEnd.
    fun endHold() {
        if (armed && !holdEnded) onEvent(HomeGestureEvent.HoldReleased)
        holdEnded = true
    }
    try {
        // A press still held after HOLD_ARM_MS is a hold: it is shown and felt before the drag starts.
        if (waitsForHoldDrag && free &&
            withTimeoutOrNull(GestureMetrics.HOLD_ARM_MS) { trackUntilMovedOrLifted(down, slop, velocity, press) } == null && !press.taken
        ) {
            armed = true
            onEvent(HomeGestureEvent.HoldArmed(down.position))
        }
        // Bounded by the long press: a press held that long is no longer the next tap.
        val decidedInTime = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis - if (armed) GestureMetrics.HOLD_ARM_MS else 0L) {
            trackUntilMovedOrLifted(down, slop, velocity, press)
        } != null
        if (waitsForHoldDrag && !press.taken && !decidedInTime) trackUntilMovedOrLifted(down, slop, velocity, press)

        val travel = press.travel
        val stillDown = press.stillDown
        val taken = press.taken
        val moved = travel.getDistance() > slop
        val holdDrag = holdDragFor(travel).takeIf { it in config.holdDrags }
        val becomesHoldDrag = mayHoldDrag && moved && stillDown && free && !taken && holdDrag != null
        if (!becomesHoldDrag) endHold()

        // A hold let go without moving is neither a tap nor a long press, whenever it lifts.
        if (!stillDown && !moved && free && !taken && !armed) return down.position

        onNotATap()
        // The rings promised a repeat; whatever this press turns into, it is not one.
        if (free && !becomesHoldDrag) onEvent(HomeGestureEvent.TapsDropped)
        if (taken || armed && !moved) return null

        if (becomesHoldDrag && holdDrag != null) {
            holdEnded = true
            followHoldDrag(down, travel, holdDrag, onEvent)
            return null
        }

        when {
            // Phase 1's long press, reached a tap later.
            stillDown && !moved && !down.isConsumed && !waitsForHoldDrag ->
                onEvent(HomeGestureEvent.Fired(HomeGesture.LongPress))

            moved || stillDown ->
                followDrag(down, travel, stillDown, velocity, config, onEvent)
                    .end?.let { end -> reportDrag(end, config, onEvent) }
        }
        return null
    } finally {
        endHold()
    }
}

private class PressTrack {
    var travel = Offset.Zero
    var stillDown = true
    var taken = false
}

private suspend fun AwaitPointerEventScope.trackUntilMovedOrLifted(down: PointerInputChange, slop: Float, velocity: VelocityTracker, press: PressTrack) {
    while (press.stillDown && !press.taken && press.travel.getDistance() <= slop) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        if (change.isConsumed) {
            press.taken = true
            break
        }
        press.travel += change.positionChange()
        velocity.addPosition(change.uptimeMillis, change.position)
        press.stillDown = change.pressed
    }
}

/** Every move counts however short: a discrete action fires on release, a slider follows [travel]. */
private suspend fun AwaitPointerEventScope.followHoldDrag(
    down: PointerInputChange,
    startTravel: Offset,
    gesture: HomeGesture,
    onEvent: (HomeGestureEvent) -> Unit,
) {
    var travel = startTravel
    var lifted = false
    onEvent(HomeGestureEvent.HoldDragStart(gesture, down.position))
    try {
        onEvent(HomeGestureEvent.HoldDrag(gesture, travel))
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            travel += change.positionChange()
            change.consume()
            if (!change.pressed) {
                // A system cancel also reports the pointer up, but as a cancel-type event.
                lifted = event.type == PointerEventType.Release
                break
            }
            onEvent(HomeGestureEvent.HoldDrag(gesture, travel))
        }
    } finally {
        onEvent(HomeGestureEvent.HoldDragEnd(gesture, lifted))
    }
}

internal fun holdDragFor(travel: Offset): HomeGesture = when {
    abs(travel.x) > abs(travel.y) ->
        if (travel.x > 0) HomeGesture.DoubleTapDragRight else HomeGesture.DoubleTapDragLeft
    travel.y < 0 -> HomeGesture.DoubleTapDragUp
    else -> HomeGesture.DoubleTapDragDown
}

/** [end] is handed back: an edge swipe may still become the first half of a double. */
private data class DragOutcome(
    val recognised: Boolean,
    val travel: Offset,
    val end: HomeGestureEvent.DragEnd? = null,
)

/** Follows the pointer to release; shared by empty-space presses and icon-claimed presses. */
private suspend fun AwaitPointerEventScope.followDrag(
    down: PointerInputChange,
    startTravel: Offset,
    startedDown: Boolean,
    velocity: VelocityTracker,
    config: HomeGestureConfig,
    onEvent: (HomeGestureEvent) -> Unit,
    recognise: (start: Offset, travel: Offset, lifted: Boolean) -> HomeGesture? = { start, travel, lifted ->
        gestureFor(start, travel, config, lifted)
    },
): DragOutcome {
    val slop = viewConfiguration.touchSlop
    var travel = startTravel
    var stillDown = startedDown
    var dragged: HomeGesture? = null
    var peak = 0f

    // First position is reported with the start; waiting a move is the lag the drawer must not have.
    fun begin(lifted: Boolean = false) {
        val recognised = recognise(down.position, travel, lifted) ?: return
        dragged = recognised
        onEvent(HomeGestureEvent.DragStart(recognised, down.position))
        val progress = progressOf(recognised, travel, config)
        peak = maxOf(peak, progress)
        onEvent(HomeGestureEvent.Drag(recognised, progress))
    }

    // A flick can cross the slop and lift in one event, and is still a swipe.
    if (travel.getDistance() > slop) begin()

    while (stillDown) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        travel += change.positionChange()
        velocity.addPosition(change.uptimeMillis, change.position)
        stillDown = change.pressed

        val justBegan = dragged == null && travel.getDistance() > slop
        if (justBegan) begin()

        val gesture = dragged ?: continue

        // Consumed once it is a home gesture, so an inner clickable is not also tapped by an edge swipe.
        change.consume()

        val progress = progressOf(gesture, travel, config)
        peak = maxOf(peak, progress)
        // `begin` already reported the first position, so the drag is not reported twice.
        if (!justBegan) onEvent(HomeGestureEvent.Drag(gesture, progress))
    }

    // A short flick from a bound corner lifts before the angle was judged; judge it with what it has.
    if (dragged == null && travel.getDistance() > slop) begin(lifted = true)

    val recognised = dragged ?: return DragOutcome(recognised = false, travel = travel)
    val speed = velocity.calculateVelocity()

    // Never held back: the finger is off the glass whatever the gesture was.
    onEvent(HomeGestureEvent.DragRelease(recognised))

    return DragOutcome(
        recognised = true,
        travel = travel,
        end = progressOf(recognised, travel, config).let { progress ->
            HomeGestureEvent.DragEnd(
                gesture = recognised,
                progress = progress,
                flung = isFling(recognised, speed.x, speed.y),
                retreated = retreatedOf(peak, progress),
            )
        },
    )
}

/** Holds an edge swipe back for a possible double, only on a side with a double bound. */
private suspend fun AwaitPointerEventScope.reportDrag(
    end: HomeGestureEvent.DragEnd,
    config: HomeGestureConfig,
    onEvent: (HomeGestureEvent) -> Unit,
) {
    val doubled = doubleFormOf(end.gesture)
    if (doubled == null || !end.committed || !config.awaitsSecondSwipe(end.gesture)) {
        onEvent(end)
        return
    }

    // Second stroke is buffered: the consumer keeps one drag state; count still goes out live for glow.
    onEvent(HomeGestureEvent.StrokeCounted(end.gesture, 1))

    val heldBack = mutableListOf<HomeGestureEvent>()
    val second = awaitSecondSwipe(end.gesture, config, live = onEvent) { heldBack += it }

    if (second != null && second.gesture == end.gesture && second.committed) {
        // The second stroke was half of one gesture, so its start and drags are dropped.
        onEvent(HomeGestureEvent.Fired(doubled))
        return
    }

    // A second stroke pushed back calls off the whole gesture, the first stroke's single included.
    if (second?.retreated != true) onEvent(end) else onEvent(end.copy(retreated = true))
    // Replayed in order and whole after the finger lifts.
    heldBack.forEach(onEvent)
    second?.let(onEvent)
}

/** Only the wait for the next press times out; a drag that outlasts it is still the same gesture. */
private suspend fun AwaitPointerEventScope.awaitSecondSwipe(
    first: HomeGesture,
    config: HomeGestureConfig,
    live: (HomeGestureEvent) -> Unit,
    onEvent: (HomeGestureEvent) -> Unit,
): HomeGestureEvent.DragEnd? {
    val down = try {
        withTimeout(GestureMetrics.DOUBLE_SWIPE_WINDOW_MS) {
            awaitFirstDown(requireUnconsumed = false)
        }
    } catch (_: PointerEventTimeoutCancellationException) {
        return null
    }

    val velocity = VelocityTracker()
    velocity.addPosition(down.uptimeMillis, down.position)

    var counted = false
    val outcome = followDrag(
        down, Offset.Zero, startedDown = true, velocity, config, onEvent,
        // The second stroke need not start in the edge band, only match the direction.
        recognise = { start, travel, lifted ->
            val recognised = gestureFor(start, travel, config, lifted)
                ?: sameDirectionEdgeSwipe(first, travel)

            // Counted once it drags the right way: a touch without travel is not a second stroke.
            if (recognised != null && !counted) {
                counted = true
                live(HomeGestureEvent.StrokeCounted(first, 2))
            }
            recognised
        },
    )

    // A press that never became a drag ends the gesture for the glow; its release may not replay.
    if (!counted) live(HomeGestureEvent.DragRelease(first))
    return outcome.end
}

/** Twice as wide as tall: a thumb's arc into a swipe up starts horizontal for a few pixels. */
internal fun sameDirectionEdgeSwipe(first: HomeGesture, travel: Offset): HomeGesture? {
    if (abs(travel.x) <= HORIZONTAL_DOMINANCE * abs(travel.y)) return null
    return when {
        first == HomeGesture.EdgeSwipeLeft && travel.x > 0 -> first
        first == HomeGesture.EdgeSwipeRight && travel.x < 0 -> first
        else -> null
    }
}

private const val HORIZONTAL_DOMINANCE = 2f

/** Gesture for a drag by start and direction; null if unbound (e.g. horizontal mid-screen). */
internal fun gestureFor(
    start: Offset,
    travel: Offset,
    config: HomeGestureConfig,
    lifted: Boolean = false,
): HomeGesture? {
    val corner = boundCornerAt(start, config)
    if (corner != null && isInwardDiagonal(corner, travel)) {
        // Only a stroke that still looks diagonal waits; a straight one is decided at the slop as before.
        val judged = lifted || travel.getDistance() >= config.cornerDecidePx
        return if (judged) corner else null
    }

    val horizontal = abs(travel.x) > abs(travel.y)

    if (horizontal) {
        val fromLeft = start.x >= config.edgeExclusionPx &&
            start.x < config.edgeExclusionPx + config.edgeBandPx
        if (fromLeft && travel.x > 0) return HomeGesture.EdgeSwipeLeft

        val rightBandEnd = config.widthPx - config.edgeExclusionPx
        val fromRight = start.x <= rightBandEnd && start.x > rightBandEnd - config.edgeBandPx
        if (fromRight && travel.x < 0) return HomeGesture.EdgeSwipeRight

        // A horizontal drag anywhere else is a stray movement, not a gesture.
        return null
    }

    // System gestures own the top (notifications) and bottom (home, app switch) for the same swipe.
    if (travel.y < 0) return if (start.y <= config.swipeUpBottomPx) HomeGesture.SwipeUp else null
    return if (start.y >= config.swipeDownTopPx) HomeGesture.SwipeDown else null
}

/** The bound corner whose square [start] lies in, measured inside the system gesture insets. */
internal fun boundCornerAt(start: Offset, config: HomeGestureConfig): HomeGesture? {
    if (config.corners.isEmpty() || config.cornerSizePx <= 0f) return null
    val left = start.x >= config.edgeExclusionPx && start.x < config.edgeExclusionPx + config.cornerSizePx
    val rightEdge = config.widthPx - config.edgeExclusionPx
    val right = start.x <= rightEdge && start.x > rightEdge - config.cornerSizePx
    val top = start.y >= config.cornerTopInsetPx && start.y < config.cornerTopInsetPx + config.cornerSizePx
    val bottomEdge = config.heightPx - config.cornerBottomInsetPx
    val bottom = start.y <= bottomEdge && start.y > bottomEdge - config.cornerSizePx
    val corner = when {
        top && left -> HomeGesture.CornerTopLeft
        top && right -> HomeGesture.CornerTopRight
        bottom && left -> HomeGesture.CornerBottomLeft
        bottom && right -> HomeGesture.CornerBottomRight
        else -> null
    }
    return corner?.takeIf { it in config.corners }
}

/** Away from the corner on both axes, and neither axis more than twice the other (about 27 to 63 degrees). */
internal fun isInwardDiagonal(corner: HomeGesture, travel: Offset): Boolean {
    val (signX, signY) = inwardOf(corner) ?: return false
    val inX = travel.x * signX
    val inY = travel.y * signY
    if (inX <= 0f || inY <= 0f) return false
    return inX <= DIAGONAL_DOMINANCE * inY && inY <= DIAGONAL_DOMINANCE * inX
}

private fun inwardOf(corner: HomeGesture): Pair<Float, Float>? = when (corner) {
    HomeGesture.CornerTopLeft -> 1f to 1f
    HomeGesture.CornerTopRight -> -1f to 1f
    HomeGesture.CornerBottomLeft -> 1f to -1f
    HomeGesture.CornerBottomRight -> -1f to -1f
    else -> null
}

private const val DIAGONAL_DOMINANCE = 2f
private const val HALF_SQRT_TWO = 0.70710677f

private fun inwardTravel(corner: HomeGesture, x: Float, y: Float): Float? {
    val (signX, signY) = inwardOf(corner) ?: return null
    return (x * signX + y * signY) * HALF_SQRT_TWO
}

/** Past the threshold once and back under it at the lift: the user pushed the swipe back to call it off. */
internal fun retreatedOf(peak: Float, progress: Float): Boolean =
    peak >= GestureMetrics.COMMIT_FRACTION && progress < GestureMetrics.COMMIT_FRACTION

/** How far through its full travel a drag is, clamped so an overshoot does not report past 1. */
internal fun progressOf(
    gesture: HomeGesture,
    travel: Offset,
    config: HomeGestureConfig,
): Float {
    val (distance, full) = when (gesture) {
        HomeGesture.SwipeUp -> -travel.y to config.verticalTravelPx
        HomeGesture.SwipeDown -> travel.y to config.verticalTravelPx
        HomeGesture.EdgeSwipeLeft -> travel.x to config.edgeTravelPx
        HomeGesture.EdgeSwipeRight -> -travel.x to config.edgeTravelPx
        else -> (inwardTravel(gesture, travel.x, travel.y) ?: return 0f) to config.edgeTravelPx
    }
    if (full <= 0f) return 0f
    return (distance / full).coerceIn(0f, 1f)
}

private fun isFling(gesture: HomeGesture, velocityX: Float, velocityY: Float): Boolean {
    val fling = GestureMetrics.FLING_VELOCITY
    return when (gesture) {
        HomeGesture.SwipeUp -> -velocityY >= fling
        HomeGesture.SwipeDown -> velocityY >= fling
        HomeGesture.EdgeSwipeLeft -> velocityX >= fling
        HomeGesture.EdgeSwipeRight -> -velocityX >= fling
        else -> (inwardTravel(gesture, velocityX, velocityY) ?: return false) >= fling
    }
}
