package com.openvuture.palvera.launcher.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TiltAngleTest {

    @Test
    fun `upright reads zero and a clockwise turn reads positive`() {
        assertEquals(0f, TiltAngle.roll(0f, 9.81f)!!, 0.01f)
        assertEquals(90f, TiltAngle.roll(-9.81f, 0f)!!, 0.01f)
        assertEquals(-90f, TiltAngle.roll(9.81f, 0f)!!, 0.01f)
    }

    @Test
    fun `a phone lying or leaned back flat has no roll`() {
        assertNull(TiltAngle.roll(0.5f, 0.8f))
        // Leaned back at about 30 degrees from flat, as at a table.
        assertNull(TiltAngle.roll(2f, 4.5f))
        assertNull(TiltAngle.roll(0f, 5.9f))
        assertEquals(0f, TiltAngle.roll(0f, 6.1f)!!, 0.01f)
    }

    @Test
    fun `a lean short of the engage angle is not a turn, from upright or from a side`() {
        // Held askew to reach an app at the top.
        assertFalse(TiltAngle.engages(roll = 45f, rest = 0f, engageDegrees = 50f))
        assertFalse(TiltAngle.engages(roll = -45f, rest = 0f, engageDegrees = 50f))
        assertTrue(TiltAngle.engages(roll = 52f, rest = 0f, engageDegrees = 50f))
        assertFalse(TiltAngle.engages(roll = 50f, rest = 90f, engageDegrees = 50f))
        assertTrue(TiltAngle.engages(roll = 35f, rest = 90f, engageDegrees = 50f))
        // From a side over upside down is not a turn the picture follows, either way round.
        assertFalse(TiltAngle.engages(roll = -170f, rest = 90f, engageDegrees = 50f))
        assertFalse(TiltAngle.engages(roll = 150f, rest = 90f, engageDegrees = 50f))
        assertTrue(TiltAngle.engages(roll = -30f, rest = -90f, engageDegrees = 50f))
    }

    @Test
    fun `an engaged turn lets go only well inside the engage angle`() {
        assertFalse(TiltAngle.releases(roll = 45f, rest = 0f, engageDegrees = 50f))
        assertTrue(TiltAngle.releases(roll = 30f, rest = 0f, engageDegrees = 50f))
    }

    @Test
    fun `an engaged turn starts from rest, so nothing jumps, and arrives short of the side`() {
        assertEquals(0f, TiltAngle.turned(roll = 50f, rest = 0f, towards = 90f, engageDegrees = 50f), 0f)
        assertEquals(90f, TiltAngle.turned(roll = 82f, rest = 0f, towards = 90f, engageDegrees = 50f), 0f)
        assertEquals(45f, TiltAngle.turned(roll = 66f, rest = 0f, towards = 90f, engageDegrees = 50f), 0.01f)
        // Back from a side.
        assertEquals(90f, TiltAngle.turned(roll = 40f, rest = 90f, towards = 0f, engageDegrees = 50f), 0f)
        assertEquals(0f, TiltAngle.turned(roll = 8f, rest = 90f, towards = 0f, engageDegrees = 50f), 0f)
        // Past the side towards upside down it stays arrived, whichever way the noise goes.
        assertEquals(90f, TiltAngle.turned(roll = -178f, rest = 0f, towards = 90f, engageDegrees = 50f), 0f)
    }

    @Test
    fun `a turn heads for the side the hand leans to, or upright from a side`() {
        assertEquals(90f, TiltAngle.towards(roll = 55f, rest = 0f), 0f)
        assertEquals(-90f, TiltAngle.towards(roll = -55f, rest = 0f), 0f)
        assertEquals(0f, TiltAngle.towards(roll = 30f, rest = 90f), 0f)
        assertEquals(0f, TiltAngle.towards(roll = -30f, rest = -90f), 0f)
    }

    @Test
    fun `the landscape picture fades in around the middle of the turn`() {
        assertEquals(0f, TiltAngle.landscapeWeight(20f), 0f)
        assertEquals(0.5f, TiltAngle.landscapeWeight(-45f), 0.01f)
        assertEquals(1f, TiltAngle.landscapeWeight(70f), 0f)
    }

    @Test
    fun `a picture the size of the screen covers it unturned and grows when turned`() {
        assertEquals(1f, TiltAngle.cover(400f, 900f, 400f, 900f, 0f), 0.001f)
        // The landscape picture turned a quarter fits the portrait screen exactly.
        assertEquals(1f, TiltAngle.cover(900f, 400f, 400f, 900f, 90f), 0.001f)
        assertEquals((400f + 900f) * 0.7071f / 400f, TiltAngle.cover(400f, 900f, 400f, 900f, 45f), 0.01f)
    }

    @Test
    fun `follow settles on the hand without overshooting and lets a twitch pass`() {
        var motion = TiltAngle.Motion(0f, 0f)
        var highest = 0f
        repeat(60) {
            motion = TiltAngle.follow(motion, 40f, 1f / 120f)
            highest = maxOf(highest, motion.degrees)
        }
        assertTrue(highest <= 40f)
        assertEquals(40f, motion.degrees, 0.5f)

        // A 30 ms twitch of 10 degrees moves the picture by far less than that.
        var twitched = TiltAngle.Motion(0f, 0f)
        repeat(4) { twitched = TiltAngle.follow(twitched, 10f, 1f / 120f) }
        assertTrue(twitched.degrees < 3f)

        // One long frame stays stable.
        assertEquals(40f, TiltAngle.follow(TiltAngle.Motion(0f, 0f), 40f, 2f).degrees, 0.5f)
    }

    @Test
    fun `a glide keeps the picture's speed and only ever slows into the side`() {
        for (start in listOf(TiltAngle.Motion(60f, 200f), TiltAngle.Motion(85f, 300f), TiltAngle.Motion(-70f, -200f))) {
            val target = if (start.velocity > 0f) 90f else -90f
            val (from, seconds) = TiltAngle.glideFrom(start, target)
            assertEquals(start, from)
            var previousSpeed = Float.MAX_VALUE
            var previous = start.degrees
            for (frame in 0..120) {
                val motion = TiltAngle.glide(from, target, seconds, frame / 240f)
                val towards = if (target > 0f) motion.degrees - previous else previous - motion.degrees
                assertTrue("never back from $start", towards >= -0.001f)
                assertTrue("never past the side from $start", kotlin.math.abs(motion.degrees) <= 90.001f)
                assertTrue("never speeds up again from $start", kotlin.math.abs(motion.velocity) <= previousSpeed + 0.5f)
                previousSpeed = kotlin.math.abs(motion.velocity)
                previous = motion.degrees
            }
            assertEquals(start.velocity, TiltAngle.glide(from, target, seconds, 0f).velocity, 0.01f)
            assertEquals(TiltAngle.Motion(target, 0f), TiltAngle.glide(from, target, seconds, 1f))
        }
    }

    @Test
    fun `a picture moving away from the side glides from rest and never goes back`() {
        val (from, seconds) = TiltAngle.glideFrom(TiltAngle.Motion(70f, -50f), 90f)
        assertEquals(TiltAngle.Motion(70f, 0f), from)
        assertEquals(0.45f, seconds, 0.001f)
        var previous = 70f
        for (frame in 0..60) {
            val degrees = TiltAngle.glide(from, 90f, seconds, frame / 120f).degrees
            assertTrue(degrees >= previous - 0.001f)
            previous = degrees
        }
    }

    @Test
    fun `the sensor wakes at half the engage angle and sleeps only well below it`() {
        // Normal engages at 50 degrees: fast from 25, slow again only under 17.5.
        assertFalse(TiltAngle.nearsEngage(20f, 0f, 50f))
        assertTrue(TiltAngle.nearsEngage(25f, 0f, 50f))
        assertFalse(TiltAngle.backFromEngage(20f, 0f, 50f))
        assertTrue(TiltAngle.backFromEngage(17f, 0f, 50f))
        // From a side the lean is measured from that side.
        assertTrue(TiltAngle.nearsEngage(60f, 90f, 50f))
        assertFalse(TiltAngle.nearsEngage(80f, 90f, 50f))
    }

    @Test
    fun `the veiled painting swaps from mid fade out to mid fade in`() {
        assertEquals(0f, TiltAngle.paintingSwap(0f), 0.0001f)
        assertEquals(0f, TiltAngle.paintingSwap(0.25f), 0.0001f)
        // Fully faded out, at the switch: half way.
        assertEquals(0.5f, TiltAngle.paintingSwap(0.5f), 0.0001f)
        assertEquals(1f, TiltAngle.paintingSwap(0.75f), 0.0001f)
        assertEquals(1f, TiltAngle.paintingSwap(1f), 0.0001f)
    }

    @Test
    fun `a declined side stays declined while the phone is held there`() {
        assertEquals(90f, TiltAngle.stillDeclined(declined = 90f, roll = 88f, displayUpright = 0f, engageDegrees = 50f))
    }

    @Test
    fun `a declined side clears once the hand comes back upright`() {
        assertNull(TiltAngle.stillDeclined(declined = 90f, roll = 10f, displayUpright = 0f, engageDegrees = 50f))
    }

    @Test
    fun `a declined side clears when the display switches there after all`() {
        assertNull(TiltAngle.stillDeclined(declined = 90f, roll = 88f, displayUpright = 90f, engageDegrees = 50f))
    }

    @Test
    fun `nothing declined stays nothing declined`() {
        assertNull(TiltAngle.stillDeclined(declined = null, roll = 88f, displayUpright = 0f, engageDegrees = 50f))
    }
}
