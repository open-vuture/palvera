package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WallpaperTransitionsTest {

    private fun rolls(choice: TransitionChoice, subjectReady: Boolean, plainReady: Boolean = true, asciiReady: Boolean = false) =
        Random(3).let { random -> (1..600).map { choice.roll(plainReady, subjectReady, asciiReady, random) } }

    private fun TransitionChoice.without(vararg kinds: TransitionKind) =
        kinds.flatMap { TransitionEffect.of(it) }.fold(this) { acc, effect -> acc.with(effect, on = false) }

    @Test
    fun `out of the box every normal effect but the cut is rolled`() {
        val effects = rolls(TransitionChoice(), subjectReady = false).map { (it as TransitionRoll.Plain).effect }.toSet()
        assertEquals(TransitionEffect.of(TransitionKind.Normal).toSet() - TransitionEffect.Cut, effects)
    }

    @Test
    fun `depth and special are only rolled with the subject ready`() {
        assertTrue(rolls(TransitionChoice(), subjectReady = false).none { it is TransitionRoll.Depth })
        assertTrue(rolls(TransitionChoice(), subjectReady = true).any { it is TransitionRoll.Depth })
    }

    @Test
    fun `a depth roll takes one subject and one background that are on`() {
        val choice = TransitionChoice().without(TransitionKind.Normal, TransitionKind.Special)
            .with(TransitionEffect.Pen, on = false)
            .with(TransitionEffect.Dissolve, on = false)
        val depth = rolls(choice, subjectReady = true).map { it as TransitionRoll.Depth }
        assertEquals(setOf(1, 2, 3), depth.map { it.style }.toSet())
        assertEquals(setOf(0, 1, 2, 3), depth.map { it.reveal }.toSet())
    }

    @Test
    fun `a special roll is a depth change with its own style and no background`() {
        val choice = TransitionChoice().without(TransitionKind.Normal, TransitionKind.Depth)
        val special = rolls(choice, subjectReady = true).map { it as TransitionRoll.Depth }
        assertEquals(setOf(4, 5, 6, 7), special.map { it.style }.toSet())
        assertEquals(setOf(0), special.map { it.reveal }.toSet())
    }

    @Test
    fun `a kind with a group all off does not run`() {
        val choice = TransitionEffect.of(TransitionKind.Depth, TransitionGroup.Background)
            .fold(TransitionChoice()) { acc, effect -> acc.with(effect, on = false) }
        assertFalse(choice.runnable(TransitionKind.Depth))
        assertTrue(rolls(choice, subjectReady = true).none { it is TransitionRoll.Depth && it.style < 4 })
    }

    @Test
    fun `everything off is a cut`() {
        val choice = TransitionChoice().without(*TransitionKind.entries.toTypedArray())
        assertEquals(TransitionRoll.Plain(TransitionEffect.Cut), choice.roll(plainReady = true, subjectReady = true, asciiReady = false, random = Random(1)))
    }

    @Test
    fun `only outline kinds on and no maps yet fades instead`() {
        val choice = TransitionChoice().without(TransitionKind.Normal)
        assertEquals(TransitionRoll.Plain(TransitionEffect.Fade), choice.roll(plainReady = true, subjectReady = false, asciiReady = false, random = Random(1)))
    }

    @Test
    fun `without the plain program only outlines run, else a cut`() {
        assertTrue(rolls(TransitionChoice(), subjectReady = true, plainReady = false).all { it is TransitionRoll.Depth })
        assertEquals(TransitionRoll.Plain(TransitionEffect.Cut), TransitionChoice().roll(plainReady = false, subjectReady = false, asciiReady = false, random = Random(1)))
    }

    @Test
    fun `only the cut on rolls the cut`() {
        val choice = TransitionChoice().without(*TransitionKind.entries.toTypedArray()).with(TransitionEffect.Cut, on = true)
        assertEquals(TransitionRoll.Plain(TransitionEffect.Cut), choice.roll(plainReady = true, subjectReady = false, asciiReady = false, random = Random(1)))
    }

    @Test
    fun `ascii is only rolled with its program and takes the effects that are on`() {
        assertTrue(rolls(TransitionChoice(), subjectReady = true, asciiReady = false).none { it is TransitionRoll.Ascii })
        val choice = TransitionChoice().without(TransitionKind.Normal, TransitionKind.Depth, TransitionKind.Special)
            .with(TransitionEffect.Flap, on = false)
        val ascii = rolls(choice, subjectReady = false, asciiReady = true).map { (it as TransitionRoll.Ascii).effect }.toSet()
        assertEquals(TransitionEffect.of(TransitionKind.Ascii).toSet() - TransitionEffect.Flap, ascii)
    }

    @Test
    fun `ascii takes its equal share beside the normal kind`() {
        val share = rolls(TransitionChoice(), subjectReady = false, asciiReady = true).count { it is TransitionRoll.Ascii } / 600f
        assertTrue("share $share", share in 0.4f..0.6f)
    }
}
