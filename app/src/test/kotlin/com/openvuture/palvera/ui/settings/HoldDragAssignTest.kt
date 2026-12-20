package com.openvuture.palvera.ui.settings

import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.data.GestureSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class HoldDragAssignTest {

    private val volume = GestureBinding(GestureAction.Volume)
    private val lock = GestureBinding(GestureAction.LockScreen)
    private val torch = GestureBinding(GestureAction.ToggleTorch)

    @Test
    fun `a slider on one end takes the other end of its axis`() {
        val settings = GestureSettings().assigned(ReassignableGesture.DoubleTapDragUp, volume)

        assertEquals(volume, settings.doubleTapDragDown)
        assertEquals(GestureBinding(), settings.doubleTapDragLeft)
    }

    @Test
    fun `replacing the slider on one end frees the other`() {
        val settings = GestureSettings()
            .assigned(ReassignableGesture.DoubleTapDragLeft, volume)
            .assigned(ReassignableGesture.DoubleTapDragRight, lock)

        assertEquals(lock, settings.doubleTapDragRight)
        assertEquals(GestureBinding(), settings.doubleTapDragLeft)
    }

    @Test
    fun `plain actions keep their own ends`() {
        val settings = GestureSettings()
            .assigned(ReassignableGesture.DoubleTapDragUp, lock)
            .assigned(ReassignableGesture.DoubleTapDragDown, torch)

        assertEquals(lock, settings.doubleTapDragUp)
        assertEquals(torch, settings.doubleTapDragDown)
    }

    @Test
    fun `other gestures are not coupled`() {
        val settings = GestureSettings().assigned(ReassignableGesture.SwipeDown, torch)

        assertEquals(torch, settings.swipeDown)
        assertEquals(GestureBinding(GestureAction.OpenAppList), settings.swipeUp)
    }
}
