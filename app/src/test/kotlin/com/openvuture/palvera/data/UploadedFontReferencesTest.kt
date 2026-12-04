package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UploadedFontReferencesTest {

    private val id = "a48f4322-7b19-4602-955f-b1f5a3289c15"

    @Test
    fun `a plain choice is emptied and reads as the slot default`() {
        val cleared = UploadedFontReferences.cleared("u:$id", id) as String
        assertEquals(DefaultFonts.text, FontChoice.decode(cleared, DefaultFonts.text))
    }

    @Test
    fun `a widget look keeps its other fields and loses only the font`() {
        val look = WidgetLook().withFont(WidgetFontRole.Figure, FontChoice.Uploaded(id)).encode()
        val cleared = UploadedFontReferences.cleared(look, id) as String
        assertEquals(WidgetLook().fonts.figure, WidgetLook.decode(cleared).fonts.figure)
    }

    @Test
    fun `a font book pair and a string set are cleared, other fonts stay`() {
        val pair = WidgetFontBook.encodePair(WidgetFonts(figure = FontChoice.Uploaded(id), label = FontChoice.Uploaded("other")))
        val decoded = WidgetFontBook.decodePair(UploadedFontReferences.cleared(pair, id) as String, WidgetFonts())
        assertEquals(WidgetFonts().figure, decoded.figure)
        assertEquals(FontChoice.Uploaded("other"), decoded.label)
        assertEquals(setOf("x", ""), UploadedFontReferences.cleared(setOf("x", "u:$id"), id))
    }

    @Test
    fun `a longer id or free text that only starts with the mention is left alone`() {
        assertNull(UploadedFontReferences.cleared("u:${id}x", id))
        assertNull(UploadedFontReferences.cleared("label u:$id here", id))
    }

    @Test
    fun `values without the font are left alone`() {
        assertNull(UploadedFontReferences.cleared("b:Barlow", id))
        assertNull(UploadedFontReferences.cleared(42, id))
    }
}
