package com.openvuture.palvera.launcher.outline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class TransitionMapsTest {

    private val w = 200
    private val h = 300
    /** A soft disc of radius 60 around (100, 150). */
    private val disc = FloatArray(w * h) { i ->
        val d = hypot((i % w - 100).toFloat(), (i / w - 150).toFloat())
        ((61f - d) / 2f).coerceIn(0f, 1f)
    }
    private val maps = TransitionMaps.build(disc, w, h, seed = 1L)!!

    private fun red(p: Int) = p shr 16 and 0xFF
    private fun green(p: Int) = p shr 8 and 0xFF
    private fun blue(p: Int) = p and 0xFF
    private fun at(x: Int, y: Int) = y * w + x

    @Test
    fun `nothing to outline gives no maps`() {
        assertNull(TransitionMaps.build(FloatArray(w * h), w, h, seed = 1L))
    }

    @Test
    fun `every pixel is opaque`() {
        assertTrue(maps.field.all { it ushr 24 == 0xFF })
        assertTrue(maps.order.all { it ushr 24 == 0xFF })
    }

    @Test
    fun `the centre is the disc's`() {
        assertEquals(0.5f, maps.centerX, 0.01f)
        assertEquals(0.5f, maps.centerY, 0.01f)
    }

    @Test
    fun `depth is full in the middle and zero outside`() {
        assertEquals(255, green(maps.field[at(100, 150)]))
        assertEquals(0, green(maps.field[at(5, 5)]))
    }

    @Test
    fun `signed distance is 128 on the edge, low inside, high outside`() {
        assertTrue(kotlin.math.abs(blue(maps.field[at(160, 150)]) - 128) <= 8)
        assertEquals(0, blue(maps.field[at(100, 150)]))
        assertEquals(255, blue(maps.field[at(5, 5)]))
    }

    @Test
    fun `the pens start at the top and meet at the bottom`() {
        val top = red(maps.field[at(100, 90)])
        val bottom = red(maps.field[at(100, 210)])
        assertTrue("top $top", top in 1..20)
        assertTrue("bottom $bottom", bottom >= 240)
        assertEquals(0, red(maps.field[at(5, 5)]))
    }

    @Test
    fun `the rest arrives outward on average`() {
        fun order(p: Int) = ((green(p) shl 8) or blue(p)) / 65535f
        val near = (0 until 360 step 10).map { a -> val r = Math.toRadians(a.toDouble()); order(maps.order[at((100 + 70 * kotlin.math.cos(r)).toInt(), (150 + 70 * kotlin.math.sin(r)).toInt())]) }.average()
        val far = listOf(at(2, 2), at(197, 2), at(2, 297), at(197, 297)).map { order(maps.order[it]) }.average()
        assertTrue("near $near far $far", near < far)
    }

    @Test
    fun `the map is at most 1280 on its long edge, aspect kept`() {
        assertEquals(575 to 1280, TransitionMaps.mapSize(1344, 2992))
        assertEquals(400 to 300, TransitionMaps.mapSize(400, 300))
    }

    @Test
    fun `the ink is nearly white in the picture's hue, grey gives the neutral`() {
        val ink = outlineInk(0xFFFF0000.toInt())
        assertTrue(ink[0] > ink[1] && ink.all { it > 0.8f })
        assertEquals(outlineInk(null).toList(), outlineInk(0xFF808080.toInt()).toList())
    }
}
