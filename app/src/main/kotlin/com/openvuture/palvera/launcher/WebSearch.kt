package com.openvuture.palvera.launcher

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import com.openvuture.palvera.data.WebSearchEngine

/** Default respects the system web search handler; named engines build a URL instead. */
object WebSearch {

    fun intentFor(query: String, engine: WebSearchEngine): Intent {
        val template = engine.urlTemplate

        return if (template == null) {
            Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(template + Uri.encode(query))).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}
