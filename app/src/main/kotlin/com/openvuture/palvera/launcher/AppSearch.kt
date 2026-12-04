package com.openvuture.palvera.launcher

/** Ranks apps against a query on a rank scale shared with every search source, so results merge. */
object AppSearch {

    const val RANK_LABEL_PREFIX = 0

    const val RANK_WORD_PREFIX = 10

    /** The query matches the initials. "gp" finds "Google Play". */
    const val RANK_INITIALS = 20

    const val RANK_SUBSTRING = 30

    /** A typo away from the start of the label or a word. "hoime" finds "Home Assistant". */
    const val RANK_TYPO = 40

    /** Blank returns all. Matches the user's renamed label. */
    fun rank(
        apps: List<InstalledApp>,
        query: String,
        labelOf: (InstalledApp) -> String = { it.label },
    ): List<SearchResult.App> {
        val needle = query.trim().lowercase()

        if (needle.isEmpty()) {
            return apps.map { SearchResult.App(it, RANK_LABEL_PREFIX) }
        }

        return apps
            .mapNotNull { app ->
                rankOf(labelOf(app).lowercase(), needle)?.let { SearchResult.App(app, it) }
            }
            // Stable, so equal ranks keep the alphabetical order they arrived in.
            .sortedBy { it.rank }
    }

    /** Both are expected lowercase. */
    fun rankOf(label: String, needle: String): Int? = when {
        label.startsWith(needle) -> RANK_LABEL_PREFIX
        wordStartsWith(label, needle) -> RANK_WORD_PREFIX
        initialsOf(label).startsWith(needle) -> RANK_INITIALS
        label.contains(needle) -> RANK_SUBSTRING
        isTypoOf(label, needle) -> RANK_TYPO
        else -> null
    }

    /** Within a typo or two of a label (word) prefix of length n-1..n+1; short queries get no tolerance. */
    private fun isTypoOf(label: String, needle: String): Boolean {
        val allowed = when {
            needle.length < MIN_TYPO_QUERY -> return false
            needle.length < TWO_TYPO_QUERY -> 1
            else -> 2
        }
        val starts = listOf(label.replace(WORD_SEPARATORS, "")) + label.split(WORD_SEPARATORS).filter { it.isNotEmpty() }
        return starts.any { start ->
            (needle.length - 1..needle.length + 1).any { length ->
                length <= start.length && editDistance(start.take(length), needle, allowed) <= allowed
            }
        }
    }

    /** Optimal string alignment distance (adjacent swaps count as one), stopped early past [limit]. */
    internal fun editDistance(a: String, b: String, limit: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > limit) return limit + 1
        val rows = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) rows[i][0] = i
        for (j in 0..b.length) rows[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = minOf(rows[i - 1][j] + 1, rows[i][j - 1] + 1, rows[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = minOf(best, rows[i - 2][j - 2] + 1)
                }
                rows[i][j] = best
            }
        }
        return rows[a.length][b.length]
    }

    private const val MIN_TYPO_QUERY = 3
    private const val TWO_TYPO_QUERY = 6

    private fun wordStartsWith(label: String, needle: String): Boolean =
        label.split(WORD_SEPARATORS).any { it.isNotEmpty() && it.startsWith(needle) }

    private fun initialsOf(label: String): String =
        label.split(WORD_SEPARATORS)
            .filter { it.isNotEmpty() }
            .map { it.first() }
            .joinToString("")

    private val WORD_SEPARATORS = Regex("[\\s\\-_.:]+")
}
