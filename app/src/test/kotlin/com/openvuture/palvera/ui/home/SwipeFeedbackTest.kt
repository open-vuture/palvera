package com.openvuture.palvera.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

/** A wrong sign puts the bulge off screen on exactly the edge no screenshot shows. */
class SwipeFeedbackTest {

    private val screen = Size(1000f, 2000f)

    @Test
    fun `a point on the edge itself lies on that edge`() {
        assertEquals(Offset(0f, 500f), SwipeEdge.Left.toScreen(away = 0f, along = 500f, size = screen))
        assertEquals(Offset(1000f, 500f), SwipeEdge.Right.toScreen(0f, 500f, screen))
        assertEquals(Offset(300f, 0f), SwipeEdge.Top.toScreen(0f, 300f, screen))
        assertEquals(Offset(300f, 2000f), SwipeEdge.Bottom.toScreen(0f, 300f, screen))
    }

    @Test
    fun `the bulge grows into the screen from every edge`() {
        assertEquals(Offset(80f, 500f), SwipeEdge.Left.toScreen(80f, 500f, screen))
        assertEquals(Offset(920f, 500f), SwipeEdge.Right.toScreen(80f, 500f, screen))
        assertEquals(Offset(300f, 80f), SwipeEdge.Top.toScreen(80f, 300f, screen))
        assertEquals(Offset(300f, 1920f), SwipeEdge.Bottom.toScreen(80f, 300f, screen))
    }
}
