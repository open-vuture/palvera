package com.openvuture.palvera.ui.theme

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainColourTest {

    private fun picture(vararg parts: Pair<Int, Int>): IntArray =
        parts.flatMap { (color, count) -> List(count) { color } }.toIntArray()

    @Test
    fun `the colour covering most of the picture wins, dark pixels included`() {
        // A night-blue poster with one bright orange stripe.
        val main = mainColourOfPixels(picture(0xFF101A3A.toInt() to 80, 0xFFFF8A20.toInt() to 20))!!
        assertTrue("$main", main.hue in 220f..240f)
    }

    @Test
    fun `a warm main colour gives way to a cool family that holds a real share`() {
        val main = mainColourOfPixels(picture(0xFFB78E51.toInt() to 60, 0xFF517A9A.toInt() to 40))!!
        assertTrue("$main", main.hue in 195f..215f)
    }

    @Test
    fun `a warm picture with only a speck of blue stays warm`() {
        val main = mainColourOfPixels(picture(0xFFB78E51.toInt() to 95, 0xFF517A9A.toInt() to 5))!!
        assertTrue("$main", inBrownBand(main.hue))
    }

    @Test
    fun `a grey picture has no main colour`() {
        assertNull(mainColourOfPixels(picture(0xFF808080.toInt() to 50, 0xFF202020.toInt() to 50)))
    }
}
