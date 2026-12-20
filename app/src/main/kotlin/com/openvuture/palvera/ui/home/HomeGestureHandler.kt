package com.openvuture.palvera.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.data.GestureSettings
import com.openvuture.palvera.launcher.phone.PhoneSlider
import com.openvuture.palvera.ui.components.LocalFeedback
import com.openvuture.palvera.ui.drawer.AppDrawerState
import com.openvuture.palvera.ui.theme.DrawerMetrics
import com.openvuture.palvera.ui.theme.GestureMetrics

/** What a gesture asks the screen for. The drawer is driven directly and is not in here. */
sealed interface HomeAction {
    data object OpenSearch : HomeAction
    data object OpenSettings : HomeAction
    data object ToggleEditing : HomeAction
    data object RandomWallpaper : HomeAction
    data class OpenApp(val componentKey: String) : HomeAction
    data class Phone(val binding: GestureBinding) : HomeAction
}

/** Stable on purpose: pointerInput keeps its first lambda and would read stale settings otherwise. */
@Composable
fun rememberHomeGestureHandler(
    settings: GestureSettings,
    drawer: AppDrawerState,
    glow: SwipeFeedbackState,
    beginSlider: (GestureAction) -> PhoneSlider?,
    onAction: (HomeAction) -> Unit,
): (HomeGestureEvent) -> Unit {
    val currentSettings by rememberUpdatedState(settings)
    val currentAction by rememberUpdatedState(onAction)
    val currentSlider by rememberUpdatedState(beginSlider)
    val feedback = LocalFeedback.current
    val sliderRangePx = with(LocalDensity.current) { GestureMetrics.holdDragRange.toPx() }

    return remember(drawer, feedback, glow, sliderRangePx) {
        // Decided at drag start: a drag with the drawer already out must not snap the panel down.
        var draggingDrawer = false
        var pastThreshold = false

        // A gesture bound to nothing stays silent: a buzz promises something will happen.
        var armed = false

        var slider: PhoneSlider? = null

        { event ->
            when (event) {
                is HomeGestureEvent.DragStart -> {
                    draggingDrawer = currentSettings.dragsDrawer(event.gesture) &&
                        drawer.progress == 0f
                    pastThreshold = false
                    armed = draggingDrawer ||
                        currentSettings.bindingFor(event.gesture).action != GestureAction.None

                    if (armed) feedback.gestureStart()
                    // Only for gestures that show nothing else; drawer drags and unbound drags look like what they are.
                    if (armed && !draggingDrawer) {
                        val binding = currentSettings.bindingFor(event.gesture)
                        glowEdgeOf(event.gesture)?.let { edge -> glow.begin(edge, event.at, binding) }
                        glowCornerOf(event.gesture)?.let { corner -> glow.beginCorner(corner, binding) }
                    }
                }

                is HomeGestureEvent.Drag -> {
                    // Gated like the glow start, so it never writes onto an edge another gesture is fading out of.
                    if (draggingDrawer) drawer.dragTo(event.progress)
                    else if (armed) glow.drag(event.progress)

                    // Each drag uses the threshold that actually decides it, so tick and glow line land together.
                    val threshold =
                        if (draggingDrawer) DrawerMetrics.SETTLE_FRACTION
                        else GestureMetrics.COMMIT_FRACTION
                    val past = event.progress >= threshold
                    if (armed && past != pastThreshold) {
                        pastThreshold = past
                        feedback.threshold()
                    }
                }

                // End the glow on the finger lifting, not the verdict, which a held edge swipe may delay.
                is HomeGestureEvent.DragRelease -> glow.end()

                // Each counted stroke of a double swipe clicks, so the thumb feels the count.
                is HomeGestureEvent.StrokeCounted -> {
                    feedback.detent()
                    glowEdgeOf(event.gesture)?.let {
                        // From the second stroke on it is the double swipe, with its own binding.
                        val counted = if (event.count >= 2) doubleFormOf(event.gesture) ?: event.gesture else event.gesture
                        glow.countStroke(it, event.count, currentSettings.bindingFor(counted))
                    }
                }

                // Silent when neither repeat is bound: feedback promises something is about to happen.
                is HomeGestureEvent.TapCounted -> {
                    val counts = currentSettings.doubleTap.action != GestureAction.None ||
                        currentSettings.tripleTap.action != GestureAction.None ||
                        listOf(currentSettings.doubleTapDragUp, currentSettings.doubleTapDragDown, currentSettings.doubleTapDragLeft, currentSettings.doubleTapDragRight)
                            .any { it.action != GestureAction.None }
                    if (counts) {
                        feedback.detent()
                        glow.countTap(event.position, event.count)
                    }
                }

                is HomeGestureEvent.DragEnd -> {
                    when {
                        draggingDrawer -> {
                            drawer.settleFromDrag(flungOpen = event.flung, flungClosed = false)
                            if (event.flung || pastThreshold) feedback.gestureEnd()
                        }

                        event.committed -> {
                            feedback.gestureEnd()
                            perform(currentSettings.bindingFor(event.gesture), drawer, currentAction)
                        }

                        else -> Unit
                    }
                    // A second stroke's buffered release may never replay; without this its lines stayed for good.
                    glow.end()
                    draggingDrawer = false
                    pastThreshold = false
                    armed = false
                }

                // The firm pick-up pulse and the large ring: the press is held, a drag can follow.
                is HomeGestureEvent.HoldArmed -> {
                    feedback.tick()
                    glow.hold(event.position)
                }

                is HomeGestureEvent.HoldReleased -> glow.release()
                is HomeGestureEvent.TapsDropped -> glow.dropTaps()

                is HomeGestureEvent.HoldDragStart -> {
                    val action = currentSettings.bindingFor(event.gesture).action
                    slider = if (action.isSlider) currentSlider(action) else null
                    // Snaps into its direction; a drag that skipped the hold gets the pick-up pulse instead.
                    if (glow.held) feedback.threshold() else feedback.tick()
                    glow.hold(event.at)
                }

                is HomeGestureEvent.HoldDrag -> slider?.let { held ->
                    // Up and right raise the level, whichever end of the axis the drag started towards.
                    val raise = if (event.gesture.isVerticalHoldDrag) -event.travel.y else event.travel.x
                    if (held.moveBy(raise / sliderRangePx)) feedback.detent()
                }

                is HomeGestureEvent.HoldDragEnd -> {
                    val binding = currentSettings.bindingFor(event.gesture)
                    // A slider's work is done while dragging; ending it must not also toggle the torch.
                    if (event.lifted && !binding.action.isSlider) {
                        perform(binding, drawer, currentAction)
                        feedback.gestureEnd()
                    }
                    slider = null
                    glow.release()
                }

                is HomeGestureEvent.Fired -> {
                    val binding = currentSettings.bindingFor(event.gesture)
                    if (binding.action != GestureAction.None) feedback.gestureEnd()
                    perform(binding, drawer, currentAction)
                    // The second stroke's release is dropped when a double happens, so this is the glow's only end.
                    glow.end()
                }
            }
        }
    }
}

private fun glowCornerOf(gesture: HomeGesture): SwipeCorner? = when (gesture) {
    HomeGesture.CornerTopLeft -> SwipeCorner.TopLeft
    HomeGesture.CornerTopRight -> SwipeCorner.TopRight
    HomeGesture.CornerBottomLeft -> SwipeCorner.BottomLeft
    HomeGesture.CornerBottomRight -> SwipeCorner.BottomRight
    else -> null
}

/** The edge a gesture starts from (its origin, not destination), or null when there is none. */
private fun glowEdgeOf(gesture: HomeGesture): SwipeEdge? = when (gesture) {
    HomeGesture.EdgeSwipeLeft -> SwipeEdge.Left
    HomeGesture.EdgeSwipeRight -> SwipeEdge.Right
    HomeGesture.SwipeUp -> SwipeEdge.Bottom
    HomeGesture.SwipeDown -> SwipeEdge.Top
    else -> null
}

internal fun perform(
    binding: GestureBinding,
    drawer: AppDrawerState,
    onAction: (HomeAction) -> Unit,
) {
    // An `OpenApp` binding whose app was uninstalled is unbound, not broken.
    if (!binding.isComplete) return

    when (binding.action) {
        GestureAction.None -> Unit
        GestureAction.OpenAppList -> drawer.open()
        GestureAction.OpenSearch -> onAction(HomeAction.OpenSearch)
        GestureAction.OpenSettings -> onAction(HomeAction.OpenSettings)
        GestureAction.EditMode -> onAction(HomeAction.ToggleEditing)
        GestureAction.RandomWallpaper -> onAction(HomeAction.RandomWallpaper)
        GestureAction.OpenApp -> binding.appKey?.let { onAction(HomeAction.OpenApp(it)) }
        GestureAction.ToggleTorch, GestureAction.TorchStrength, GestureAction.Volume, GestureAction.ToggleRinger,
        GestureAction.PlayPause, GestureAction.NextTrack, GestureAction.PreviousTrack,
        GestureAction.OpenAlarms, GestureAction.OpenTimers, GestureAction.StartTimer, GestureAction.LockScreen,
        -> onAction(HomeAction.Phone(binding))
    }
}

private val HomeGesture.isVerticalHoldDrag: Boolean
    get() = this == HomeGesture.DoubleTapDragUp || this == HomeGesture.DoubleTapDragDown
