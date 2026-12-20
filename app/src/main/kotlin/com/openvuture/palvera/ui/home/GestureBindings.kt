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
    HomeGesture.DoubleTapDragUp -> doubleTapDragUp
    HomeGesture.DoubleTapDragDown -> doubleTapDragDown
    HomeGesture.DoubleTapDragLeft -> doubleTapDragLeft
    HomeGesture.DoubleTapDragRight -> doubleTapDragRight
    HomeGesture.CornerTopLeft -> cornerTopLeft
    HomeGesture.CornerTopRight -> cornerTopRight
    HomeGesture.CornerBottomLeft -> cornerBottomLeft
    HomeGesture.CornerBottomRight -> cornerBottomRight
}

/** The pointer loop only takes over a dragged second tap in these directions. */
fun GestureSettings.boundHoldDrags(): Set<HomeGesture> = buildSet {
    if (doubleTapDragUp.isBound) add(HomeGesture.DoubleTapDragUp)
    if (doubleTapDragDown.isBound) add(HomeGesture.DoubleTapDragDown)
    if (doubleTapDragLeft.isBound) add(HomeGesture.DoubleTapDragLeft)
    if (doubleTapDragRight.isBound) add(HomeGesture.DoubleTapDragRight)
}

/** An unbound corner is not recognised, so its stroke stays an edge swipe or a swipe up or down. */
fun GestureSettings.boundCorners(): Set<HomeGesture> = buildSet {
    if (cornerTopLeft.isBound) add(HomeGesture.CornerTopLeft)
    if (cornerTopRight.isBound) add(HomeGesture.CornerTopRight)
    if (cornerBottomLeft.isBound) add(HomeGesture.CornerBottomLeft)
    if (cornerBottomRight.isBound) add(HomeGesture.CornerBottomRight)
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

