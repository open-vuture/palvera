package com.openvuture.palvera.launcher.svg

import android.content.res.AssetManager
import com.openvuture.palvera.launcher.AppSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** One bundled Lucide icon: its name, its search terms, and its markup inside the 24x24 frame. */
data class LucideIcon(val name: String, val terms: List<String>, val markup: String) {
    /** A complete SVG document in Lucide's own frame and stroke, for [parseSvgGlyph]. */
    fun toSvg(): String =
        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">$markup</svg>"""
}

/** Read once, off the main thread: 2171 lines, about half a megabyte. */
class LucideCatalog(private val assets: AssetManager) {
    private val lock = Mutex()
    private var icons: List<LucideIcon>? = null

    suspend fun all(): List<LucideIcon> = lock.withLock {
        icons ?: withContext(Dispatchers.IO) { read() }.also { icons = it }
    }

    suspend fun named(name: String): LucideIcon? = all().firstOrNull { it.name == name }

    private fun read(): List<LucideIcon> =
        assets.open(ASSET).bufferedReader().useLines { lines -> lines.mapNotNull(::parseLine).toList() }

    companion object {
        private const val ASSET = "lucide/icons.tsv"

        internal fun parseLine(line: String): LucideIcon? {
            val columns = line.split('\t')
            if (columns.size != COLUMNS || columns[0].isBlank()) return null
            val terms = columns[1].split(',').map { it.trim() }.filter { it.isNotEmpty() }
            return LucideIcon(columns[0], terms, columns[2])
        }

        /** Ranked like app search: name as label, search terms as later words; blank keeps all. */
        fun search(icons: List<LucideIcon>, query: String): List<LucideIcon> {
            val needle = query.trim().lowercase()
            if (needle.isEmpty()) return icons
            return icons
                .mapNotNull { icon ->
                    val byName = AppSearch.rankOf(icon.name.replace('-', ' '), needle)
                    val byTerm = icon.terms.mapNotNull { AppSearch.rankOf(it.lowercase(), needle) }.minOrNull()
                        ?.plus(TERM_PENALTY)
                    listOfNotNull(byName, byTerm).minOrNull()?.let { icon to it }
                }
                // Same rank, shorter name first: "house" is a closer answer to "house" than "house-plus".
                .sortedWith(compareBy({ it.second }, { it.first.name.length }))
                .map { it.first }
        }

        private const val COLUMNS = 3

        /** A hit on a search term ranks behind the same kind of hit on the name. */
        private const val TERM_PENALTY = 5
    }
}
