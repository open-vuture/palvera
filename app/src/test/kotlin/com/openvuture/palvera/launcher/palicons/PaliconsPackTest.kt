package com.openvuture.palvera.launcher.palicons

import com.openvuture.palvera.launcher.svg.parseSvgGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PaliconsPackTest {

    @Test
    fun `glyph lines split into name and svg range`() {
        val bytes = "a\t<svg/>\nbroken line\nbb\t<svg x=\"1\"/>".toByteArray()
        val ranges = PaliconsPack.glyphRangesOf(bytes)
        assertEquals(listOf("a", "bb"), ranges.keys.toList())
        assertEquals("<svg x=\"1\"/>", String(bytes.sliceArray(ranges.getValue("bb"))))
    }

    @Test
    fun `every bundled glyph parses and every filter entry points at one`() {
        val bytes = File("src/main/assets/palicons/glyphs.tsv").readBytes()
        val ranges = PaliconsPack.glyphRangesOf(bytes)
        assertTrue(ranges.size > 10_000)
        val broken = ranges.filter { (_, range) ->
            runCatching { parseSvgGlyph(String(bytes.sliceArray(range))) }.isFailure
        }.keys
        assertEquals(emptySet<String>(), broken)

        val targets = File("src/main/assets/palicons/appfilter.tsv").readLines().map { it.substringAfter('\t') }
        assertTrue(targets.size > 20_000)
        assertEquals(emptyList<String>(), targets.filterNot { it in ranges }.distinct())
    }
}
