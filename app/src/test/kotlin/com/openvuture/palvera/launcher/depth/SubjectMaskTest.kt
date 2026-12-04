package com.openvuture.palvera.launcher.depth

import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectMaskTest {

    @Test
    fun `feather is transparent below the low edge and opaque above the high one`() {
        assertEquals(0f, SubjectMask.feather(0.2f), 0f)
        assertEquals(1f, SubjectMask.feather(0.9f), 0f)
        assertEquals(0.5f, SubjectMask.feather(0.5f), 1e-6f)
    }

    @Test
    fun `a depth key gives back its picture id, underscores and all`() {
        assertEquals("pic_2026_a", depthKeyEntryId(depthKey(WallpaperEntry("pic_2026_a"), 1344, 2992)))
    }

    @Test
    fun `a stored mask reads back within one step of what was stored`() {
        val values = FloatArray(16) { it / 15f }
        val restored = SubjectMask.decode(SubjectMask(4, values).encode())!!
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                assertEquals(values[y * 4 + x], restored.valueAt(x, y, 4, 4), 1f / 255f)
            }
        }
        assertEquals(null, SubjectMask.decode(ByteArray(15)))
    }

    @Test
    fun `a uniform mask reads the same value everywhere at any size`() {
        val mask = SubjectMask(4, FloatArray(16) { 0.8f })
        assertEquals(0.8f, mask.valueAt(0, 0, 1344, 2992), 1e-6f)
        assertEquals(0.8f, mask.valueAt(1343, 2991, 1344, 2992), 1e-6f)
    }

    @Test
    fun `cells map onto the picture per axis, undoing the squash`() {
        // Left half subject, right half not, in a 2x2 grid.
        val mask = SubjectMask(2, floatArrayOf(1f, 0f, 1f, 0f))
        // A wide picture: its leftmost pixels are the left cell, the rightmost the right one.
        assertEquals(1f, mask.valueAt(0, 0, 400, 100), 1e-6f)
        assertEquals(0f, mask.valueAt(399, 99, 400, 100), 1e-6f)
        // The middle sits between the two cell centres.
        assertEquals(0.5f, mask.valueAt(199, 50, 400, 100), 0.01f)
        assertEquals(255, mask.alphaAt(0, 0, 400, 100))
        assertEquals(0, mask.alphaAt(399, 0, 400, 100))
    }

    @Test
    fun `a cloud of half-probable cells is no subject`() {
        // 30% of the picture leans towards subject, none of it with any certainty.
        val unsure = SubjectMask(10, FloatArray(100) { if (it < 30) 0.55f else 0f })
        assertTrue(unsure.coverage > SubjectMask.MIN_COVERAGE)
        assertFalse(unsure.hasSubject)

        // The same area with a sure core and a soft rim is a subject.
        val sure = SubjectMask(10, FloatArray(100) { if (it < 20) 0.95f else if (it < 30) 0.4f else 0f })
        assertTrue(sure.hasSubject)
    }

    @Test
    fun `an unsure head on a sure body is a subject and comes out whole`() {
        // A figure: body sure, head at 0.25, as the model answered for a sitting figure seen from behind.
        val values = FloatArray(400) { i ->
            val x = i % 20
            val y = i / 20
            when {
                y in 12..19 && x in 5..14 -> 0.95f
                y in 5..11 && x in 6..13 -> 0.25f
                else -> 0f
            }
        }
        val figure = SubjectMask(20, values)

        assertTrue(figure.hasSubject)
        assertEquals(255, figure.alphaAt(9, 8, 20, 20))
        // A patch as unsure but touching nothing sure stays out.
        val loose = SubjectMask(20, FloatArray(400) { i -> if (i % 20 < 3 && i / 20 < 3) 0.25f else if (i / 20 > 12) 0.95f else 0f })
        assertEquals(0, loose.alphaAt(1, 1, 20, 20))
    }

    @Test
    fun `nothing and everything are both no subject`() {
        assertFalse(SubjectMask(10, FloatArray(100)).hasSubject)
        assertFalse(SubjectMask(10, FloatArray(100) { 1f }).hasSubject)
        assertTrue(SubjectMask(10, FloatArray(100) { if (it < 20) 1f else 0f }).hasSubject)
    }

    @Test
    fun `model input scales by the brightest channel and normalises`() {
        // One pure white pixel and one black pixel.
        val input = modelInput(intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt()))
        assertEquals(6, input.size)
        assertEquals((1f - 0.485f) / 0.229f, input[0], 1e-5f)
        assertEquals((0f - 0.406f) / 0.225f, input[5], 1e-5f)
    }

    @Test
    fun `model input of a dark picture is stretched to full range first`() {
        val dim = 0xFF404040.toInt()
        assertEquals((1f - 0.485f) / 0.229f, modelInput(intArrayOf(dim))[0], 1e-5f)
    }

    @Test
    fun `the cache key changes with anything that changes the drawn wallpaper`() {
        val entry = WallpaperEntry("abc")
        val base = depthKey(entry, 1080, 2400)
        assertEquals(base, depthKey(entry, 1080, 2400))
        assertNotEquals(base, depthKey(entry.copy(fit = WallpaperFit.entries.last()), 1080, 2400))
        assertNotEquals(base, depthKey(entry.copy(zoom = 1.5f), 1080, 2400))
        assertNotEquals(base, depthKey(entry.copy(offsetY = 0.3f), 1080, 2400))
        assertNotEquals(base, depthKey(entry, 1344, 2992))
        assertTrue(base.startsWith("abc_"))
    }
}
