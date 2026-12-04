package com.openvuture.palvera.launcher.palicons

import android.content.res.AssetManager
import android.util.Log
import java.io.IOException
import com.openvuture.palvera.launcher.svg.SvgParseException
import com.openvuture.palvera.launcher.svg.parseSvgGlyph

/** Read once off the main thread (4.5 MB SVG); glyph text stays as bytes to avoid doubling memory. */
class PaliconsPack(private val assets: AssetManager) {

    private class Contents(
        val glyphBytes: ByteArray,
        /** Glyph name to its SVG's start and end in [glyphBytes]. */
        val glyphRanges: Map<String, IntRange>,
        /** `package/activity` to glyph name. */
        val filter: Map<String, String>,
    )

    private val lock = Any()
    private var contents: Contents? = null

    fun glyphNameFor(packKey: String): String? = loaded().filter[packKey]

    /** In file order. */
    fun names(): List<String> = loaded().glyphRanges.keys.toList()

    fun drawable(name: String): GlyphDrawable? {
        val loaded = loaded()
        val range = loaded.glyphRanges[name] ?: return null
        val svg = String(loaded.glyphBytes, range.first, range.last - range.first + 1, Charsets.UTF_8)
        return try {
            GlyphDrawable(parseSvgGlyph(svg))
        } catch (e: SvgParseException) {
            Log.w(TAG, "palicon $name is not a readable glyph", e)
            null
        }
    }

    /** Reads the pack ahead of the icons that will need it. Off the main thread. */
    fun prepare() {
        loaded()
    }

    private fun loaded(): Contents = synchronized(lock) {
        contents ?: read().also { contents = it }
    }

    private fun read(): Contents = try {
        readAssets()
    } catch (e: IOException) {
        // An empty pack leaves every app on its own icon, and is not re-read for every icon.
        Log.e(TAG, "cannot read $GLYPHS or $APPFILTER, Palicons draws nothing", e)
        Contents(ByteArray(0), emptyMap(), emptyMap())
    }

    private fun readAssets(): Contents {
        val startedAt = System.currentTimeMillis()
        val bytes = assets.open(GLYPHS).use { it.readBytes() }
        val ranges = glyphRangesOf(bytes)
        val filter = assets.open(APPFILTER).bufferedReader().useLines { lines ->
            lines.mapNotNull { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) null else line.substring(0, tab) to line.substring(tab + 1)
            }.toMap()
        }
        Log.i(TAG, "${ranges.size} glyphs, ${filter.size} components, read in ${System.currentTimeMillis() - startedAt}ms")
        return Contents(bytes, ranges, filter)
    }

    companion object {
        /** An app could claim this package name, so IconPackRepository drops it from installed packs. */
        const val PACKAGE = "com.openvuture.palvera.palicons"
        const val LABEL = "Palicons"

        private const val TAG = "Palicons"
        private const val GLYPHS = "palicons/glyphs.tsv"
        private const val APPFILTER = "palicons/appfilter.tsv"

        /** `name<TAB>svg<LF>` lines to name -> byte range of the svg. Names are ASCII file names. */
        internal fun glyphRangesOf(bytes: ByteArray): Map<String, IntRange> {
            val ranges = LinkedHashMap<String, IntRange>()
            var lineStart = 0
            while (lineStart < bytes.size) {
                val lineEnd = bytes.indexOf('\n'.code.toByte(), lineStart).let { if (it < 0) bytes.size else it }
                val tab = bytes.indexOf('\t'.code.toByte(), lineStart)
                if (tab in (lineStart + 1) until lineEnd) {
                    val name = String(bytes, lineStart, tab - lineStart, Charsets.US_ASCII)
                    ranges[name] = (tab + 1) until lineEnd
                }
                lineStart = lineEnd + 1
            }
            return ranges
        }

        private fun ByteArray.indexOf(byte: Byte, from: Int): Int {
            for (i in from until size) if (this[i] == byte) return i
            return -1
        }
    }
}
