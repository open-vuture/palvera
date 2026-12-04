package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FontChoiceTest {
    private val fallback = FontChoice.Builtin(ClockFont.Syne)

    @Test
    fun `both kinds survive a round trip`() {
        val builtin = FontChoice.Builtin(ClockFont.SpaceMono)
        val uploaded = FontChoice.Uploaded("a1b2-c3")

        assertEquals(builtin, FontChoice.decode(builtin.encode(), fallback))
        assertEquals(uploaded, FontChoice.decode(uploaded.encode(), fallback))
    }

    @Test
    fun `a bare enum name from before uploads still reads as that face`() {
        assertEquals(FontChoice.Builtin(ClockFont.Fraunces), FontChoice.decode("Fraunces", fallback))
    }

    @Test
    fun `a retired bundled face reads as its successor in the same slot`() {
        assertEquals(FontChoice.Builtin(ClockFont.BagelFatOne), FontChoice.decode("b:Anton", fallback))
        assertEquals(FontChoice.Builtin(ClockFont.BagelFatOne), FontChoice.decode("b:OutfitHeavy", fallback))
        assertEquals(FontChoice.Builtin(ClockFont.SpaceMono), FontChoice.decode("JetBrainsMono", fallback))
        assertEquals(FontChoice.Builtin(ClockFont.Fraunces), FontChoice.decode("b:InstrumentSerif", fallback))
        assertEquals(FontChoice.Builtin(ClockFont.Syne), FontChoice.decode("b:SpaceGrotesk", fallback))
        assertEquals(FontChoice.Builtin(ClockFont.Comfortaa), FontChoice.decode("b:Outfit", fallback))
    }

    @Test
    fun `junk and unknown names fall back`() {
        assertEquals(fallback, FontChoice.decode(null, fallback))
        assertEquals(fallback, FontChoice.decode("", fallback))
        assertEquals(fallback, FontChoice.decode("b:NoSuchFont", fallback))
        assertEquals(fallback, FontChoice.decode("u:", fallback))
    }

    @Test
    fun `an id that could leave the font directory is refused`() {
        assertEquals(fallback, FontChoice.decode("u:../settings", fallback))
        assertEquals(fallback, FontChoice.decode("u:a/b", fallback))
        assertFalse(isValidFontId("ä"))
        assertFalse(isValidFontId("x".repeat(65)))
        assertTrue(isValidFontId("0f3c-9a"))
    }
}
