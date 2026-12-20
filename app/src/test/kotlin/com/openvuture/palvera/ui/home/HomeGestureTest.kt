package com.openvuture.palvera.ui.home

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Direction and distance rules for drag classification; pure arithmetic. */
class HomeGestureTest {

    private val config = HomeGestureConfig(
        widthPx = 1000f,
        verticalTravelPx = 2000f,
        edgeTravelPx = 300f,
        edgeBandPx = 100f,
        edgeExclusionPx = 40f,
        cutout = null,
    )

    private val middle = Offset(500f, 1000f)

    @Test
    fun `a drag upwards is a swipe up`() {
        assertEquals(HomeGesture.SwipeUp, gestureFor(middle, Offset(0f, -200f), config))
    }

    @Test
    fun `a drag downwards is a swipe down`() {
        assertEquals(HomeGesture.SwipeDown, gestureFor(middle, Offset(0f, 200f), config))
    }

    @Test
    fun `a swipe down from the top band is the system's, a swipe up from there is still ours`() {
        val banded = config.copy(swipeDownTopPx = 400f)
        val nearTop = Offset(500f, 300f)

        assertNull(gestureFor(nearTop, Offset(0f, 200f), banded))
        assertEquals(HomeGesture.SwipeUp, gestureFor(nearTop, Offset(0f, -200f), banded))
        assertEquals(HomeGesture.SwipeDown, gestureFor(middle, Offset(0f, 200f), banded))
    }

    @Test
    fun `a swipe up from the bottom band is the system's, a swipe down from there is still ours`() {
        val banded = config.copy(swipeUpBottomPx = 1800f)
        val nearBottom = Offset(500f, 1900f)

        assertNull(gestureFor(nearBottom, Offset(0f, -200f), banded))
        assertEquals(HomeGesture.SwipeDown, gestureFor(nearBottom, Offset(0f, 200f), banded))
        assertEquals(HomeGesture.SwipeUp, gestureFor(middle, Offset(0f, -200f), banded))
    }

    @Test
    fun `a mostly vertical drag still counts as vertical`() {
        assertEquals(HomeGesture.SwipeUp, gestureFor(middle, Offset(-80f, -200f), config))
    }

    @Test
    fun `a horizontal drag in the middle of the screen is not a gesture`() {
        assertNull(gestureFor(middle, Offset(200f, 10f), config))
    }

    @Test
    fun `a drag starting inside the system back inset is not ours`() {
        // Anything under edgeExclusionPx belongs to the platform's back gesture.
        assertNull(gestureFor(Offset(20f, 1000f), Offset(200f, 0f), config))
        assertNull(gestureFor(Offset(985f, 1000f), Offset(-200f, 0f), config))
    }

    @Test
    fun `a drag starting in the left band is an edge swipe`() {
        assertEquals(
            HomeGesture.EdgeSwipeLeft,
            gestureFor(Offset(60f, 1000f), Offset(200f, 0f), config),
        )
    }

    @Test
    fun `a drag starting in the right band is an edge swipe`() {
        assertEquals(
            HomeGesture.EdgeSwipeRight,
            gestureFor(Offset(900f, 1000f), Offset(-200f, 0f), config),
        )
    }

    @Test
    fun `an edge swipe has to travel inwards`() {
        // Rightwards from the right band is a drag off the screen, not a swipe in.
        assertNull(gestureFor(Offset(900f, 1000f), Offset(200f, 0f), config))
    }

    @Test
    fun `a drag past the band but outside it is not an edge swipe`() {
        assertNull(gestureFor(Offset(400f, 1000f), Offset(200f, 0f), config))
    }

    @Test
    fun `progress is the share of the full travel`() {
        assertEquals(0.5f, progressOf(HomeGesture.SwipeUp, Offset(0f, -1000f), config), 0.001f)
        assertEquals(0.25f, progressOf(HomeGesture.SwipeDown, Offset(0f, 500f), config), 0.001f)
    }

    @Test
    fun `progress never reports past a full drag`() {
        assertEquals(1f, progressOf(HomeGesture.SwipeUp, Offset(0f, -9000f), config), 0.001f)
    }

    @Test
    fun `a drag the wrong way reports no progress`() {
        assertEquals(0f, progressOf(HomeGesture.SwipeUp, Offset(0f, 400f), config), 0.001f)
    }

    @Test
    fun `an edge swipe measures against its own shorter travel`() {
        assertEquals(0.5f, progressOf(HomeGesture.EdgeSwipeLeft, Offset(150f, 0f), config), 0.001f)
        assertEquals(0.5f, progressOf(HomeGesture.EdgeSwipeRight, Offset(-150f, 0f), config), 0.001f)
    }

    @Test
    fun `a gesture with no travel has no progress`() {
        assertEquals(0f, progressOf(HomeGesture.DoubleTap, Offset(0f, -500f), config), 0.001f)
        assertEquals(0f, progressOf(HomeGesture.CutoutTap, Offset(0f, -500f), config), 0.001f)
    }

    @Test
    fun `a zero travel configuration cannot divide by zero`() {
        val unmeasured = config.copy(verticalTravelPx = 0f)
        assertEquals(0f, progressOf(HomeGesture.SwipeUp, Offset(0f, -500f), unmeasured), 0.001f)
    }

    @Test
    fun `the second swipe of a double only has to match the direction`() {
        assertEquals(
            HomeGesture.EdgeSwipeLeft,
            sameDirectionEdgeSwipe(HomeGesture.EdgeSwipeLeft, Offset(200f, 10f)),
        )
        assertEquals(
            HomeGesture.EdgeSwipeRight,
            sameDirectionEdgeSwipe(HomeGesture.EdgeSwipeRight, Offset(-200f, 10f)),
        )
    }

    @Test
    fun `a second swipe the wrong way is not the double's second stroke`() {
        assertNull(sameDirectionEdgeSwipe(HomeGesture.EdgeSwipeLeft, Offset(-200f, 0f)))
        assertNull(sameDirectionEdgeSwipe(HomeGesture.EdgeSwipeRight, Offset(200f, 0f)))
    }

    @Test
    fun `a vertical second drag is not the double's second stroke`() {
        assertNull(sameDirectionEdgeSwipe(HomeGesture.EdgeSwipeLeft, Offset(50f, -200f)))
    }

    @Test
    fun `only edge swipes have a same-direction second form`() {
        assertNull(sameDirectionEdgeSwipe(HomeGesture.SwipeUp, Offset(200f, 0f)))
    }

    @Test
    fun `a double tap drag takes the direction it mostly went`() {
        assertEquals(HomeGesture.DoubleTapDragUp, holdDragFor(Offset(5f, -20f)))
        assertEquals(HomeGesture.DoubleTapDragDown, holdDragFor(Offset(-5f, 20f)))
        assertEquals(HomeGesture.DoubleTapDragLeft, holdDragFor(Offset(-20f, 5f)))
        assertEquals(HomeGesture.DoubleTapDragRight, holdDragFor(Offset(20f, -5f)))
    }

    private val cornered = config.copy(
        heightPx = 2000f,
        cornerSizePx = 120f,
        cornerTopInsetPx = 60f,
        cornerBottomInsetPx = 80f,
        cornerDecidePx = 50f,
        corners = setOf(HomeGesture.CornerTopLeft, HomeGesture.CornerBottomRight),
    )

    @Test
    fun `a diagonal from a bound corner towards the middle is that corner`() {
        assertEquals(HomeGesture.CornerTopLeft, gestureFor(Offset(80f, 100f), Offset(60f, 70f), cornered))
        assertEquals(HomeGesture.CornerBottomRight, gestureFor(Offset(920f, 1880f), Offset(-70f, -60f), cornered))
    }

    @Test
    fun `a stroke from a bound corner waits until it has travelled far enough to judge`() {
        assertNull(gestureFor(Offset(80f, 100f), Offset(20f, 25f), cornered))
    }

    @Test
    fun `a straight stroke from a bound corner stays the edge swipe or vertical swipe it was`() {
        assertEquals(HomeGesture.EdgeSwipeLeft, gestureFor(Offset(80f, 100f), Offset(200f, 10f), cornered))
        assertEquals(HomeGesture.SwipeUp, gestureFor(Offset(920f, 1880f), Offset(-5f, -200f), cornered))
    }

    @Test
    fun `an unbound corner and the system insets are not corners`() {
        assertEquals(HomeGesture.EdgeSwipeRight, gestureFor(Offset(920f, 100f), Offset(-70f, 60f), cornered))
        // Above the top inset belongs to the shade.
        assertNull(boundCornerAt(Offset(80f, 40f), cornered))
        // Below the bottom inset belongs to the assistant's corner swipe.
        assertNull(boundCornerAt(Offset(920f, 1950f), cornered))
    }

    @Test
    fun `a diagonal heading out of the screen is not a corner swipe`() {
        assertEquals(false, isInwardDiagonal(HomeGesture.CornerTopLeft, Offset(-60f, -60f)))
    }

    @Test
    fun `corner progress runs along the diagonal`() {
        assertEquals(0.5f, progressOf(HomeGesture.CornerTopLeft, Offset(106.066f, 106.066f), cornered), 0.001f)
    }

    @Test
    fun `a short diagonal flick from a bound corner counts once the finger lifts`() {
        assertEquals(HomeGesture.CornerTopLeft, gestureFor(Offset(80f, 100f), Offset(20f, 25f), cornered, lifted = true))
    }

    @Test
    fun `a short straight flick from a bound corner is decided at once, as before corners existed`() {
        assertEquals(HomeGesture.EdgeSwipeLeft, gestureFor(Offset(80f, 100f), Offset(30f, 2f), cornered))
    }
}

