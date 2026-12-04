package com.openvuture.palvera.ui.menu

import com.openvuture.palvera.launcher.svg.parseSvgGlyph
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SvgGlyphVectorTest {

    @Test
    fun `path data Compose cannot read gives no vector instead of a crash`() {
        val glyph = parseSvgGlyph("""<svg viewBox="0 0 24 24"><path d="M0 0 X10"/></svg>""")
        assertNull(glyph.toImageVectorOrNull())
    }

    @Test
    fun `a valid file becomes a vector`() {
        val glyph = parseSvgGlyph("""<svg viewBox="0 0 24 24"><path d="M12 2L2 22h20Z"/></svg>""")
        assertNotNull(glyph.toImageVectorOrNull())
    }
}
