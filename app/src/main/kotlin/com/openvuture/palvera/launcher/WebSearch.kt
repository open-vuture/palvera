package com.openvuture.palvera.launcher

import android.app.SearchManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.openvuture.palvera.data.WebSearchEngine

object WebSearch {

    /** Only the Google app usually handles [Intent.ACTION_WEB_SEARCH]; without it a browser takes over. */
    private val withoutSystemSearch = WebSearchEngine.DuckDuckGo

    fun hasSystemSearch(packages: PackageManager): Boolean =
        packages.resolveActivity(Intent(Intent.ACTION_WEB_SEARCH), PackageManager.MATCH_DEFAULT_ONLY) != null

    fun intentFor(query: String, engine: WebSearchEngine, hasSystemSearch: Boolean): Intent {
        val template = engine.urlTemplate
            ?: withoutSystemSearch.urlTemplate.takeUnless { hasSystemSearch }
            ?: return Intent(Intent.ACTION_WEB_SEARCH)
                .putExtra(SearchManager.QUERY, query)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return Intent(Intent.ACTION_VIEW, Uri.parse(template + Uri.encode(query)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
