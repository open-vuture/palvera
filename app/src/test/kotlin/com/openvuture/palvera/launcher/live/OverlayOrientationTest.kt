package com.openvuture.palvera.launcher.live

import com.openvuture.palvera.launcher.live.OverlayOrientation.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayOrientationTest {

    private val idle = OverlayOrientation.Inputs(
        levelTurns = true,
        overlayOpen = true,
        pictureTurning = false,
        leavingFrom = null,
        leavingTowards = null,
        hidden = false,
        keptUpright = null,
    )

    private fun leaning(hidden: Boolean) = idle.copy(leavingFrom = 0f, leavingTowards = 90f, hidden = hidden)

    @Test
    fun `without an overlay Android turns the display, held only while the picture turns`() {
        assertEquals(Request.Free, OverlayOrientation.decide(idle.copy(overlayOpen = false, keptUpright = 90f)))
        assertEquals(Request.Held, OverlayOrientation.decide(idle.copy(overlayOpen = false, pictureTurning = true)))
    }

    @Test
    fun `without level turns nothing is forced`() {
        assertEquals(Request.Free, OverlayOrientation.decide(leaning(hidden = true).copy(levelTurns = false)))
    }

    @Test
    fun `the display holds while content shows and switches once it is gone`() {
        assertEquals(Request.Held, OverlayOrientation.decide(leaning(hidden = false)))
        assertEquals(Request.At(90f), OverlayOrientation.decide(leaning(hidden = true)))
    }

    @Test
    fun `content coming back before the switch holds again`() {
        assertEquals(Request.Held, OverlayOrientation.decide(leaning(hidden = false).copy(keptUpright = 0f)))
    }

    @Test
    fun `after the switch the display stays at the kept side`() {
        assertEquals(Request.At(90f), OverlayOrientation.decide(idle.copy(keptUpright = 90f)))
    }

    @Test
    fun `with an overlay open Android never switches on its own, except when the engine lets Android decide`() {
        assertEquals(Request.Held, OverlayOrientation.decide(idle))
        assertEquals(Request.Free, OverlayOrientation.decide(idle.copy(keptUpright = 90f, androidDecides = true)))
    }

    @Test
    fun `upside down from upright the content does not leave`() {
        assertEquals(0f, TiltAngle.sheetFade(180f, 0f), 0f)
        assertEquals(0f, TiltAngle.sheetFade(-170f, 0f), 0f)
        assertEquals(1f, TiltAngle.sheetFade(85f, 0f), 0f)
    }

    @Test
    fun `a side turned over to the other side lets the kept side go`() {
        assertTrue(TiltAngle.overUpsideDown(-90f, 90f))
        assertTrue(TiltAngle.overUpsideDown(175f, 0f))
        assertFalse(TiltAngle.overUpsideDown(20f, 90f))
    }
}
