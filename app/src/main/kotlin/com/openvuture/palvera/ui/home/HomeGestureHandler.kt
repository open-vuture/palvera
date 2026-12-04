package com.openvuture.palvera.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.data.GestureSettings
import com.openvuture.palvera.ui.components.LocalFeedback
import com.openvuture.palvera.ui.drawer.AppDrawerState
import com.openvuture.palvera.ui.theme.DrawerMetrics
import com.openvuture.palvera.ui.theme.GestureMetrics

/** What a gesture asks the screen for. The drawer is driven directly and is not in here. */
sealed interface HomeAction {
    data object OpenSearch : HomeAction
    data object OpenSettings : HomeAction
    data object ToggleEditing : HomeAction
    data class OpenApp(val componentKey: String) : HomeAction
}

/** Stable on purpose: pointerInput keeps its first lambda and would read stale settings otherwise. */
@Composable
fun rememberHomeGestureHandler(
    settings: GestureSettings,
    drawer: AppDrawerState,
    glow: SwipeFeedbackState,
    onAction: (HomeAction) -> Unit,
): (HomeGestureEvent) -> Unit {
    val currentSettings by rememberUpdatedState(settings)
    val currentAction by rememberUpdatedState(onAction)
    val feedback = LocalFeedback.current

    return remember(drawer, feedback, glow) {
        // Decided at drag start: a drag with the drawer already out must not snap the panel down.
        var draggingDrawer = false
        var pastThreshold = false

        // A gesture bound to nothing stays silent: a buzz promises something will happen.
        var armed = false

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
                        glowEdgeOf(event.gesture)?.let { edge ->
                            glow.begin(edge, event.at, currentSettings.bindingFor(event.gesture))
                        }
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
                        currentSettings.tripleTap.action != GestureAction.None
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
        GestureAction.OpenApp -> binding.appKey?.let { onAction(HomeAction.OpenApp(it)) }
    }
}
