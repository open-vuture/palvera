package com.openvuture.palvera.launcher

/** One search row of any kind; ranked as one list so a contact can outrank an app. */
sealed interface SearchResult {

    /** Lower sorts first. Set by the ranker, not by the source. */
    val rank: Int

    data class App(val app: InstalledApp, override val rank: Int) : SearchResult

    data class Contact(
        val id: Long,
        val name: String,
        val lookupKey: String,
        /** Null when the contact has no photo; the UI draws an initial instead. */
        val photoUri: String?,
        override val rank: Int,
    ) : SearchResult

    /** Always last when web search is on, so a failed search is never a dead end. */
    data class WebSearch(val query: String) : SearchResult {
        override val rank: Int = Int.MAX_VALUE
    }
}

/** Results arrive debounced; react to this query, not the one being typed. */
data class SearchResults(val query: String = "", val items: List<SearchResult> = emptyList())
