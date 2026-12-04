package com.openvuture.palvera.launcher.depth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectCropTest {

    /** A 320 grid with a sure square from cell [from] to [to] (inclusive) on both axes. */
    private fun square(from: Int, to: Int) =
        SubjectMask(320, FloatArray(320 * 320) { i -> if (i % 320 in from..to && i / 320 in from..to) 0.95f else 0f })

    @Test
    fun `the box is the subject padded by its own size`() {
        // Cells 100 to 199 of 320 on a 1000 x 2000 picture: 312.5 to 625 across, 625 to 1250 down.
        val box = SubjectCrop.boxFor(square(100, 199), 1000, 2000)!!
        assertEquals(275, box.left) // 312.5 less 12 % of 312.5
        assertEquals(663, box.right)
        assertEquals(550, box.top)
        assertEquals(1325, box.bottom)
    }

    @Test
    fun `the box stays inside the picture`() {
        val box = SubjectCrop.boxFor(square(0, 150), 1080, 2400)!!
        assertEquals(0, box.left)
        assertEquals(0, box.top)
        assertTrue(box.right <= 1080 && box.bottom <= 2400)
    }

    @Test
    fun `a subject that fills nearly the whole picture gets no second look`() {
        assertNull(SubjectCrop.boxFor(square(10, 309), 1080, 2400))
        assertNull(SubjectCrop.boxFor(SubjectMask(320, FloatArray(320 * 320)), 1080, 2400))
        // Full width but a third of the height still gains a lot down the picture.
        val band = SubjectMask(320, FloatArray(320 * 320) { i -> if (i / 320 in 100..199) 0.95f else 0f })
        assertNotNull(SubjectCrop.boxFor(band, 1080, 2400))
    }

    @Test
    fun `inside the box the second look decides, outside the first`() {
        val width = 1000
        val height = 2000
        val first = square(100, 199)
        val box = SubjectCrop.boxFor(first, width, height)!!
        // The second look sees nothing in the box's left half: a piece the first look added wrongly.
        val second = SubjectMask(320, FloatArray(320 * 320) { i -> if (i % 320 >= 160) 0.9f else 0f })
        val combined = SubjectCrop.combine(first, second, box, width, height)

        // Finer than the first look, about 320 cells across the box.
        assertTrue(combined.columns > 320 && combined.rows > 320)
        assertEquals(0f, combined.valueAt(box.left + 40, (box.top + box.bottom) / 2, width, height), 0.01f)
        assertEquals(0.9f, combined.valueAt(box.right - 40, (box.top + box.bottom) / 2, width, height), 0.01f)
        assertEquals(first.valueAt(10, 10, width, height), combined.valueAt(10, 10, width, height), 0.01f)
    }

    @Test
    fun `a combined grid is stored and read back with its own size`() {
        val values = FloatArray(400 * 700) { (it % 400) / 400f }
        val restored = SubjectMask.decode(SubjectMask(400, 700, values).encode())!!
        assertEquals(400, restored.columns)
        assertEquals(700, restored.rows)
        assertEquals(values[123], restored.sample((123 + 0.5f) / 400, 0.5f / 700), 1f / 255f)
        // The old format, one raw byte per cell of a square, is not taken for a mask.
        assertNull(SubjectMask.decode(ByteArray(320 * 320)))
    }
}
