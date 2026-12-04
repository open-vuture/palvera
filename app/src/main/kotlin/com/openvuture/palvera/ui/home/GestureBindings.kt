package com.openvuture.palvera.ui.home

import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.data.GestureSettings
import com.openvuture.palvera.ui.menu.CornerButtonGestureConfig

/** Long press is not configurable: it is the only way into rearranging the home screen. */
fun GestureSettings.bindingFor(gesture: HomeGesture): GestureBinding = when (gesture) {
    HomeGesture.SwipeUp -> swipeUp
    HomeGesture.SwipeDown -> swipeDown
    HomeGesture.EdgeSwipeLeft -> edgeSwipeLeft
    HomeGesture.EdgeSwipeRight -> edgeSwipeRight
    HomeGesture.DoubleEdgeSwipeLeft -> edgeDoubleSwipeLeft
    HomeGesture.DoubleEdgeSwipeRight -> edgeDoubleSwipeRight
    HomeGesture.DoubleTap -> doubleTap
    HomeGesture.TripleTap -> tripleTap
    HomeGesture.CutoutTap -> cutoutTap
    HomeGesture.LongPress -> GestureBinding(GestureAction.EditMode)
    HomeGesture.ButtonDoubleTap -> buttonDoubleTap
    HomeGesture.ButtonTripleTap -> buttonTripleTap
    HomeGesture.ButtonHold -> buttonHold
    HomeGesture.ButtonSwipeVertical -> buttonSwipeVertical
    HomeGesture.ButtonSwipeHorizontal -> buttonSwipeHorizontal
}

/** Only the upward swipe: a downward drag would move the drawer away from the finger. */
fun GestureSettings.dragsDrawer(gesture: HomeGesture): Boolean =
    gesture == HomeGesture.SwipeUp && swipeUp.action == GestureAction.OpenAppList

/** An OpenApp whose app is gone must not delay the tap or swallow a swipe. */
fun GestureSettings.cornerButtonConfig(): CornerButtonGestureConfig = CornerButtonGestureConfig(
    doubleTap = buttonDoubleTap.isBound,
    tripleTap = buttonTripleTap.isBound,
    hold = buttonHold.isBound,
    swipeVertical = buttonSwipeVertical.isBound,
    swipeHorizontal = buttonSwipeHorizontal.isBound,
)

private val GestureBinding.isBound: Boolean get() = action != GestureAction.None && isComplete
