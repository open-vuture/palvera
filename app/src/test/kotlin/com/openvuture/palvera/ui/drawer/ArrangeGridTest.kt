package com.openvuture.palvera.ui.drawer

import org.junit.Assert.assertEquals
import org.junit.Test

class ArrangeGridTest {

    @Test
    fun `an app moved forward shifts the ones between back`() =
        assertEquals(listOf("b", "c", "a", "d"), listOf("a", "b", "c", "d").moved(0, 2))

    @Test
    fun `an app moved back shifts the ones between forward`() =
        assertEquals(listOf("d", "a", "b", "c"), listOf("a", "b", "c", "d").moved(3, 0))

    @Test
    fun `a move out of range leaves the order alone`() =
        assertEquals(listOf("a", "b"), listOf("a", "b").moved(0, 5))

    @Test
    fun `the grid scrolls only inside the edge zones`() {
        assertEquals(0f, edgeSpeed(fingerY = 500f, viewportHeight = 1000f, zone = 100f, maxStep = 20f))
        assertEquals(-20f, edgeSpeed(fingerY = 0f, viewportHeight = 1000f, zone = 100f, maxStep = 20f))
        assertEquals(10f, edgeSpeed(fingerY = 950f, viewportHeight = 1000f, zone = 100f, maxStep = 20f))
    }
}
