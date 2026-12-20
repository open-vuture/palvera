package com.openvuture.palvera.launcher.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChangeGateTest {

    private val stillToStill = ChangeFacts(
        canAnimate = true,
        userPicked = true,
        visible = true,
        outgoingId = "old",
        outgoingIsVideo = false,
        outgoingVideoHasFrame = false,
        incomingId = "new",
        sameShape = true,
    )

    @Test
    fun `a still to a still animates`() = assertNull(changeBlocker(stillToStill))

    @Test
    fun `a still to a video animates`() = assertNull(changeBlocker(stillToStill.copy(incomingId = "video")))

    @Test
    fun `a playing video to anything animates`() =
        assertNull(changeBlocker(stillToStill.copy(outgoingIsVideo = true, outgoingVideoHasFrame = true)))

    @Test
    fun `a video without a frame yet cuts`() =
        assertEquals("the outgoing video has not drawn yet", changeBlocker(stillToStill.copy(outgoingIsVideo = true)))

    @Test
    fun `a slideshow change cuts`() =
        assertEquals("not picked by the user", changeBlocker(stillToStill.copy(userPicked = false)))

    @Test
    fun `the first picture cuts`() =
        assertEquals("nothing was shown before", changeBlocker(stillToStill.copy(outgoingId = null)))

    @Test
    fun `the same entry cuts`() =
        assertEquals("same picture", changeBlocker(stillToStill.copy(outgoingId = "new")))

    @Test
    fun `a new surface shape cuts`() =
        assertEquals("the surface changed shape", changeBlocker(stillToStill.copy(sameShape = false)))

    @Test
    fun `no change program cuts before anything else`() =
        assertEquals("no GLES 3 change program", changeBlocker(stillToStill.copy(canAnimate = false, visible = false)))
}
