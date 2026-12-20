package com.openvuture.palvera.launcher.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneSliderTest {

    @Test
    fun `a full range drag runs from the start to the top`() {
        assertEquals(25, PhoneSlider.levelAfter(start = 10, max = 25, minimum = 0, fraction = 1f))
    }

    @Test
    fun `a drag the other way lowers and stops at the minimum`() {
        assertEquals(5, PhoneSlider.levelAfter(start = 10, max = 25, minimum = 0, fraction = -0.2f))
        assertEquals(1, PhoneSlider.levelAfter(start = 10, max = 25, minimum = 1, fraction = -2f))
    }

    @Test
    fun `a torch without dimming switches on past half the range`() {
        assertEquals(0, PhoneSlider.levelAfter(start = 0, max = 1, minimum = 0, fraction = 0.4f))
        assertEquals(1, PhoneSlider.levelAfter(start = 0, max = 1, minimum = 0, fraction = 0.6f))
    }

    @Test
    fun `the level is only applied when it changes`() {
        val applied = mutableListOf<Int>()
        val slider = PhoneSlider(start = 4, max = 10, minimum = 0) { applied += it; true }

        assertFalse(slider.moveBy(0.01f))
        assertTrue(slider.moveBy(0.1f))
        assertFalse(slider.moveBy(0.12f))
        assertTrue(slider.moveBy(-0.1f))
        assertEquals(listOf(5, 3), applied)
    }

    @Test
    fun `a refused level is tried again on the next move instead of counting as reached`() {
        var refuse = true
        val slider = PhoneSlider(start = 0, max = 10, minimum = 0) { !refuse }

        assertFalse(slider.moveBy(0.5f))
        refuse = false
        assertTrue(slider.moveBy(0.5f))
    }
}
