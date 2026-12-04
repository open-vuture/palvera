package com.openvuture.palvera.launcher.outline

import org.junit.Assert.assertEquals
import org.junit.Test

class ContoursTest {

    private fun rect(mask: BooleanArray, w: Int, x0: Int, y0: Int, x1: Int, y1: Int, value: Boolean = true) {
        for (y in y0..y1) for (x in x0..x1) mask[y * w + x] = value
    }

    @Test
    fun `a filled square has one contour along its border, starting top left`() {
        val w = 12; val h = 12
        val mask = BooleanArray(w * h).also { rect(it, w, 3, 3, 7, 7) }
        val found = Contours.of(mask, w, h, minLength = 1, minArea = 1)
        assertEquals(1, found.size)
        assertEquals(16, found[0].size)            // the 5 x 5 square's border cells
        assertEquals(3 * w + 3, found[0][0])
        assertEquals(found[0].toSet().size, found[0].size)
    }

    @Test
    fun `a ring has its outside and its hole`() {
        val w = 20; val h = 20
        val mask = BooleanArray(w * h).also { rect(it, w, 2, 2, 15, 15); rect(it, w, 6, 6, 10, 10, value = false) }
        assertEquals(2, Contours.of(mask, w, h, minLength = 1, minArea = 1).size)
    }

    @Test
    fun `background touching the border is no hole, and specks are dropped`() {
        val w = 20; val h = 20
        val mask = BooleanArray(w * h).also { rect(it, w, 0, 0, 19, 9); it[15 * w + 15] = true }
        // The half-plane's background reaches the border; the single cell is under minArea.
        assertEquals(1, Contours.of(mask, w, h, minLength = 1, minArea = 2).size)
    }
}
