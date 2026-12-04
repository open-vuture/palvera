package com.openvuture.palvera.ui.alphabet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListLayoutTest {

    private fun layout(count: Int, roomPx: Float = 540f) =
        ListLayout.of(count, stripPx = 540f, roomPx = roomPx, rowPx = 56f, minRowPx = 40f)

    @Test
    fun `every list is centred on the strip's middle`() {
        for (count in listOf(1, 3, 8)) {
            val list = layout(count)
            assertEquals(56f, list.rowPx)
            assertEquals(270f, list.topPx + list.shownPx / 2, 0.01f)
            assertEquals(0f, list.maxScrollPx)
        }
    }

    @Test
    fun `a long letter shrinks its rows to fit the room`() {
        val list = layout(12)
        assertEquals(45f, list.rowPx)
        assertEquals(540f, list.shownPx, 0.01f)
        assertEquals(0f, list.maxScrollPx, 0.01f)
    }

    @Test
    fun `a long letter takes the room beyond the strip`() {
        val list = layout(20, roomPx = 900f)
        assertEquals(45f, list.rowPx)
        assertEquals(270f, list.topPx + list.shownPx / 2, 0.01f)
        assertTrue(list.topPx < 0f)
        assertEquals(0, list.indexAt(0f, 1f, 220f, scrollPx = 0f))
    }

    @Test
    fun `a letter longer than the room stays one column and scrolls to its last app`() {
        val list = layout(30)
        assertEquals(40f, list.rowPx)
        assertEquals(540f, list.shownPx)
        assertEquals(30 * 40f - 540f, list.maxScrollPx, 0.01f)
        assertEquals(29, list.indexAt(10f, 539f, 220f, scrollPx = list.maxScrollPx))
        assertEquals(13, list.indexAt(10f, 539f, 220f, scrollPx = 0f))
        assertNull(list.indexAt(-1f, 0f, 220f, 0f))
        assertNull(list.indexAt(221f, 0f, 220f, 0f))
        assertNull(list.indexAt(10f, 541f, 220f, 0f))
    }
}
