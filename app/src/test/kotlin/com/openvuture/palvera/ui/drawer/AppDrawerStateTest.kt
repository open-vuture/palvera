package com.openvuture.palvera.ui.drawer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Drag direction: getting the sign backwards just clamps, so the panel silently refuses to move. */
class AppDrawerStateTest {

    private fun openDrawer(): AppDrawerState =
        AppDrawerState(CoroutineScope(Dispatchers.Unconfined)).apply {
            travelPx = 1000f
            dragTo(1f)
        }

    @Test
    fun `dragging down closes`() {
        val drawer = openDrawer()
        drawer.dragBy(250f)
        assertEquals(0.75f, drawer.progress, 0.001f)
    }

    @Test
    fun `dragging up opens`() {
        val drawer = openDrawer()
        drawer.dragTo(0.5f)
        drawer.dragBy(-250f)
        assertEquals(0.75f, drawer.progress, 0.001f)
    }

    @Test
    fun `a drag never leaves the panel's travel`() {
        val drawer = openDrawer()
        drawer.dragBy(9000f)
        assertEquals(0f, drawer.progress, 0.001f)

        drawer.dragBy(-9000f)
        assertEquals(1f, drawer.progress, 0.001f)
    }

    @Test
    fun `a drag before the panel has been measured does nothing`() {
        val drawer = AppDrawerState(CoroutineScope(Dispatchers.Unconfined))
        drawer.dragTo(1f)
        drawer.dragBy(500f)
        assertEquals(1f, drawer.progress, 0.001f)
    }

    @Test
    fun `visibility follows the panel off the screen`() {
        val drawer = openDrawer()
        assertTrue(drawer.isVisible)

        drawer.dragTo(0f)
        assertFalse(drawer.isVisible)
    }

    /** Leftover grid scroll after release must not cancel the settle and stall the close halfway. */
    @Test
    fun `leftovers from the grid's own fling do not move the panel`() {
        val drawer = openDrawer()
        val connection = drawerNestedScrollConnection(drawer)

        connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, 250f),
            source = NestedScrollSource.SideEffect,
        )

        assertEquals(1f, drawer.progress, 0.001f)
    }

    @Test
    fun `a finger still moves the panel`() {
        val drawer = openDrawer()
        val connection = drawerNestedScrollConnection(drawer)

        val consumed = connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, 250f),
            source = NestedScrollSource.UserInput,
        )

        assertEquals(0.75f, drawer.progress, 0.001f)
        assertEquals(250f, consumed.y, 0.001f)
    }

    @Test
    fun `open is the panel all the way out, visible is any of it`() {
        // Keyboard waits for this, not isVisible, which is true from the drag's first pixel.
        val drawer = AppDrawerState(CoroutineScope(Dispatchers.Unconfined)).apply {
            travelPx = 1000f
        }

        drawer.dragTo(0.01f)
        assertTrue(drawer.isVisible)
        assertFalse(drawer.isOpen)

        drawer.dragTo(0.99f)
        assertFalse(drawer.isOpen)

        drawer.dragTo(1f)
        assertTrue(drawer.isOpen)
    }
}
