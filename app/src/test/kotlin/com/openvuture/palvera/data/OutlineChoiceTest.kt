package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OutlineChoiceTest {

    @Test
    fun `a chosen style is always its own shader index`() {
        assertEquals(0, OutlineStyle.Pen.roll(Random(1)))
        assertEquals(3, OutlineStyle.Silhouette.roll(Random(1)))
        assertEquals(4, OutlineReveal.Dissolve.roll(Random(1)))
    }

    @Test
    fun `random rolls every shader index and nothing outside them`() {
        val random = Random(7)
        val styles = (1..400).map { OutlineStyle.Random.roll(random) }.toSet()
        val reveals = (1..400).map { OutlineReveal.Random.roll(random) }.toSet()
        assertEquals(setOf(0, 1, 2, 3), styles)
        assertEquals(setOf(0, 1, 2, 3, 4), reveals)
        assertTrue(OutlineStyle.entries.first() == OutlineStyle.Random)
    }
}
