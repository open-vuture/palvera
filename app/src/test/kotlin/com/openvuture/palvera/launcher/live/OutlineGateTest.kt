package com.openvuture.palvera.launcher.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OutlineGateTest {

    private val stillToStill = ChangeFacts(
        outlineOn = true,
        canOutline = true,
        visible = true,
        outgoingId = "old",
        outgoingIsVideo = false,
        outgoingVideoHasFrame = false,
        incomingId = "new",
        sameShape = true,
    )

    @Test
    fun `a still to a still outlines`() = assertNull(outlineBlocker(stillToStill))

    @Test
    fun `a still to a video outlines`() = assertNull(outlineBlocker(stillToStill.copy(incomingId = "video")))

    @Test
    fun `a playing video to anything outlines`() =
        assertNull(outlineBlocker(stillToStill.copy(outgoingIsVideo = true, outgoingVideoHasFrame = true)))

    @Test
    fun `a video without a frame yet cuts`() =
        assertEquals("the outgoing video has not drawn yet", outlineBlocker(stillToStill.copy(outgoingIsVideo = true)))

    @Test
    fun `the first picture cuts`() =
        assertEquals("nothing was shown before", outlineBlocker(stillToStill.copy(outgoingId = null)))

    @Test
    fun `the same entry cuts`() =
        assertEquals("same picture", outlineBlocker(stillToStill.copy(outgoingId = "new")))

    @Test
    fun `a new surface shape cuts`() =
        assertEquals("the surface changed shape", outlineBlocker(stillToStill.copy(sameShape = false)))

    @Test
    fun `the setting off cuts before anything else`() =
        assertEquals("the setting is off", outlineBlocker(stillToStill.copy(outlineOn = false, visible = false)))
}
