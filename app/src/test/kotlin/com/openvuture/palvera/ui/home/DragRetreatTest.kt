package com.openvuture.palvera.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pushing a swipe back to where it came from is the way to call it off. */
class DragRetreatTest {

    @Test
    fun `a swipe pushed back under the threshold is cancelled even when flicked`() {
        val end = HomeGestureEvent.DragEnd(HomeGesture.EdgeSwipeLeft, progress = 0.1f, flung = true, retreated = true)
        assertFalse(end.committed)
    }

    @Test
    fun `a flick that never went back still counts`() {
        assertTrue(HomeGestureEvent.DragEnd(HomeGesture.CornerBottomLeft, progress = 0.1f, flung = true).committed)
    }

    @Test
    fun `a swipe held past the threshold counts`() {
        assertTrue(HomeGestureEvent.DragEnd(HomeGesture.EdgeSwipeRight, progress = 0.6f, flung = false).committed)
    }

    @Test
    fun `back under the threshold after reaching it is a retreat`() {
        assertTrue(retreatedOf(peak = 0.3f, progress = 0.29f))
        assertTrue(retreatedOf(peak = 0.8f, progress = 0f))
    }

    @Test
    fun `never past the threshold, or out past it again, is no retreat`() {
        assertFalse(retreatedOf(peak = 0.29f, progress = 0.1f))
        assertFalse(retreatedOf(peak = 0.8f, progress = 0.3f))
        assertFalse(retreatedOf(peak = 0.8f, progress = 0.5f))
    }
}
