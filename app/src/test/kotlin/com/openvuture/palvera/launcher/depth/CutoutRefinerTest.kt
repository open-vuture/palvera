package com.openvuture.palvera.launcher.depth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CutoutRefinerTest {

    private val width = 128
    private val height = 16

    /** Dark background left of [edge], bright subject from it on, as full-size ARGB rows. */
    private fun picture(edge: Int, subject: Int, background: Int) = IntArray(width * height) { i ->
        if (i % width >= edge) subject else background
    }

    /** Four by four pixel averages, as the small grid the refiner works on. */
    private fun shrink(pixels: IntArray): IntArray {
        val sw = width / 4
        val sh = height / 4
        return IntArray(sw * sh) { i ->
            val sx = i % sw
            val sy = i / sw
            var r = 0; var g = 0; var b = 0
            for (dy in 0 until 4) for (dx in 0 until 4) {
                val p = pixels[(sy * 4 + dy) * width + sx * 4 + dx]
                r += p shr 16 and 0xFF; g += p shr 8 and 0xFF; b += p and 0xFF
            }
            (0xFF shl 24) or ((r / 16) shl 16) or ((g / 16) shl 8) or (b / 16)
        }
    }

    /** Stretched, the mask ramps over pixels 56 to 72, centred on 64. */
    private val blurryMask = SubjectMask(8, 2, FloatArray(16) { if (it % 8 >= 4) 1f else 0f })

    private fun refinedRow(pixels: IntArray): IntArray {
        val refiner = CutoutRefiner(shrink(pixels), width / 4, height / 4, width, height, blurryMask)
        val row = pixels.copyOfRange(8 * width, 9 * width)
        refiner.paintRow(row, 8, null)
        return row
    }

    @Test
    fun `the edge snaps to the picture's own step and is tight`() {
        // The picture's edge sits at 61, three pixels off the mask's centre.
        val row = refinedRow(picture(edge = 61, subject = 0xFFD0D0D0.toInt(), background = 0xFF303030.toInt()))
        val alphas = row.map { it ushr 24 }
        val soft = alphas.indices.filter { alphas[it] in 1..254 }
        // Before: bilinear and smoothstep left a ramp of about 15 pixels.
        val before = (0 until width).count { blurryMask.alphaAt(it, 8, width, height) in 1..254 }
        assertTrue("old ramp was $before pixels", before >= 12)
        assertTrue("soft pixels $soft", soft.size <= 2)
        assertTrue("soft pixels $soft", soft.all { it in 59..62 })
        assertTrue((0..58).all { alphas[it] == 0 })
        assertTrue((61 until width).all { alphas[it] == 255 })
    }

    @Test
    fun `solid subject keeps its own colour and the background goes`() {
        val subject = 0xFFD08040.toInt()
        val row = refinedRow(picture(edge = 64, subject = subject, background = 0xFF203040.toInt()))
        assertEquals(subject, row[100])
        assertEquals(0, row[20])
    }
}
