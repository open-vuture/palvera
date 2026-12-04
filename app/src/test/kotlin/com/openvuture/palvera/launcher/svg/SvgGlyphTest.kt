package com.openvuture.palvera.launcher.svg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SvgGlyphTest {

    @Test
    fun `a single filled path keeps its data and the view box`() {
        val glyph = parseSvgGlyph(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="M12 2L2 22h20Z"/></svg>""",
        )

        assertEquals(SvgGlyph.ViewBox(0f, 0f, 24f, 24f), glyph.viewBox)
        val shape = glyph.nodes.single() as SvgNode.Shape
        assertEquals("M12 2L2 22h20Z", shape.pathData)
        assertTrue(shape.filled)
        assertFalse(shape.stroked)
    }

    @Test
    fun `an offset view box is kept as it is`() {
        val glyph = parseSvgGlyph(
            """<svg viewBox="-12 -6 48 36" width="96"><circle cx="12" cy="12" r="10"/></svg>""",
        )

        assertEquals(SvgGlyph.ViewBox(-12f, -6f, 48f, 36f), glyph.viewBox)
        assertTrue((glyph.nodes.single() as SvgNode.Shape).pathData.startsWith("M2.0,12.0"))
    }

    @Test
    fun `several paths, a stroked group and a transform all survive`() {
        val glyph = parseSvgGlyph(
            """
            <?xml version="1.0"?>
            <!-- exported by some editor -->
            <svg width="24" height="24" fill="none" stroke="currentColor" stroke-width="2">
              <defs><path id="ignored" d="M0 0h1"/></defs>
              <path d="M4 7h16"/>
              <g transform="translate(2,3) rotate(45 12 12)">
                <path d="M4 12h16"/>
                <rect x="2" y="2" width="4" height="4" rx="1"/>
              </g>
              <path d="M4 17h16" style="stroke-width:3"/>
            </svg>
            """.trimIndent(),
        )

        assertEquals(SvgGlyph.ViewBox(0f, 0f, 24f, 24f), glyph.viewBox)
        assertEquals(3, glyph.nodes.size)
        val first = glyph.nodes[0] as SvgNode.Shape
        assertFalse(first.filled)
        assertTrue(first.stroked)
        assertEquals(2f, first.strokeWidth)

        val group = glyph.nodes[1] as SvgNode.Group
        assertEquals(
            listOf(Transform.Translate(2f, 3f), Transform.Rotate(45f, 12f, 12f)),
            group.transforms,
        )
        assertEquals(2, group.children.size)
        assertEquals(3f, (glyph.nodes[2] as SvgNode.Shape).strokeWidth)
    }

    @Test(expected = SvgParseException::class)
    fun `a file without shapes is refused`() {
        parseSvgGlyph("""<svg viewBox="0 0 24 24"><text x="0" y="12">Hi</text></svg>""")
    }

    @Test(expected = SvgParseException::class)
    fun `a file that is not an SVG is refused`() {
        parseSvgGlyph("""<html><body>not an icon</body></html>""")
    }

    @Test
    fun `a matrix without skew becomes translate, rotate and scale`() {
        val steps = transformsOf("matrix(2 0 0 2 5 6)")

        assertEquals(Transform.Translate(5f, 6f), steps[0])
        assertEquals(0f, (steps[1] as Transform.Rotate).degrees, 0.001f)
        assertEquals(Transform.Scale(2f, 2f), steps[2])
    }

    @Test(expected = SvgParseException::class)
    fun `groups nested past the limit are refused, not a stack overflow`() {
        val deep = "<g>".repeat(5_000) + "<path d=\"M0 0h1\"/>" + "</g>".repeat(5_000)
        parseSvgGlyph("<svg viewBox=\"0 0 24 24\">$deep</svg>")
    }

    @Test(expected = SvgParseException::class)
    fun `too many elements are refused`() {
        val many = "<path d=\"M0 0h1\"/>".repeat(3_000)
        parseSvgGlyph("<svg viewBox=\"0 0 24 24\">$many</svg>")
    }

    @Test(timeout = 2_000)
    fun `an unterminated comment or tag ends the scan quickly`() {
        val broken = "<svg viewBox=\"0 0 24 24\"><path d=\"M0 0h1\"/>" + "<!--" + "<".repeat(100_000)
        parseSvgGlyph(broken)
    }

    @Test(expected = SvgParseException::class)
    fun `a file over the size cap is refused`() {
        parseSvgGlyph("<svg viewBox=\"0 0 24 24\"><path d=\"M0 0h1\"/>" + " ".repeat(300 * 1024) + "</svg>")
    }
}
