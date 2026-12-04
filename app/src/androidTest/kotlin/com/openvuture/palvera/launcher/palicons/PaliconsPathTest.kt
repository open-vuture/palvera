package com.openvuture.palvera.launcher.palicons

import androidx.core.graphics.PathParser
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.openvuture.palvera.launcher.svg.SvgNode
import com.openvuture.palvera.launcher.svg.parseSvgGlyph
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Every glyph path must pass Android's PathParser; GlyphDrawable silently drops a rejected path. */
@RunWith(AndroidJUnit4::class)
class PaliconsPathTest {

    @Test
    fun everyGlyphPathParsesOnTheDevice() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val bytes = assets.open("palicons/glyphs.tsv").use { it.readBytes() }
        val rejected = PaliconsPack.glyphRangesOf(bytes).filter { (_, range) ->
            val glyph = parseSvgGlyph(String(bytes.sliceArray(range)))
            glyph.nodes.flatMap(::pathDataOf).any { data ->
                runCatching { PathParser.createPathFromPathData(data) }.isFailure
            }
        }.keys
        assertEquals(emptySet<String>(), rejected)
    }

    private fun pathDataOf(node: SvgNode): List<String> = when (node) {
        is SvgNode.Shape -> listOf(node.pathData)
        is SvgNode.Group -> node.children.flatMap(::pathDataOf)
    }
}
