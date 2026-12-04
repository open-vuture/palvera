package com.openvuture.palvera.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Classification of a measured legacy icon; the measuring needs a Drawable, this does not. */
class IconContentTest {

    @Test
    fun `artwork reaching the edges is full bleed`() {
        assertTrue(IconContent(0f, 0f, 1f, 1f).isFullBleed)
    }

    @Test
    fun `a small logo in a transparent square is not full bleed`() {
        assertFalse(IconContent(0.3f, 0.3f, 0.7f, 0.7f).isFullBleed)
    }

    @Test
    fun `artwork with a hairline margin still counts as full bleed`() {
        // A pixel or two from anti-aliasing or rounded corners is not a drawn margin.
        assertTrue(IconContent(0.02f, 0.02f, 0.98f, 0.98f).isFullBleed)
    }

    @Test
    fun `artwork inset by a tenth is plated rather than stretched`() {
        assertFalse(IconContent(0.1f, 0.1f, 0.9f, 0.9f).isFullBleed)
    }

    @Test
    fun `the centre is where the artwork is, not where the square is`() {
        val offCentre = IconContent(0f, 0.2f, 0.4f, 0.6f)
        assertEquals(0.2f, offCentre.centerX, 0.001f)
        assertEquals(0.4f, offCentre.centerY, 0.001f)
    }

    @Test
    fun `width and height are the artwork's own`() {
        val content = IconContent(0.25f, 0.1f, 0.75f, 0.9f)
        assertEquals(0.5f, content.width, 0.001f)
        assertEquals(0.8f, content.height, 0.001f)
        assertEquals(0.4f, content.coverage, 0.001f)
    }
}
