package com.openvuture.palvera.ui

import com.openvuture.palvera.data.SearchSettings
import com.openvuture.palvera.launcher.AppCustomizations
import com.openvuture.palvera.launcher.AppSearch
import com.openvuture.palvera.launcher.InstalledApp
import com.openvuture.palvera.launcher.SearchResult

/** Ranked results for [query]: apps, contacts, then web search. Pure apart from [contactsMatching]. */
internal fun rankSearch(
    query: String,
    state: PalveraUiState,
    contactsMatching: (String) -> List<SearchResult>,
): List<SearchResult> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return emptyList()

    val settings = state.settings.search
    val results = mutableListOf<SearchResult>()

    if (settings.searchApps) {
        results += AppSearch.rank(
            apps = state.visibleApps.map { it.app },
            query = trimmed,
            labelOf = { state.customizations.labelFor(it) },
        )
    }
    if (settings.searchContacts) results += contactsMatching(trimmed)

    results.sortBy { it.rank }

    // Always last, always offered: a search that found nothing still leads somewhere.
    if (settings.searchWeb) results += SearchResult.WebSearch(trimmed)
    return results
}

/** The app list as the drawer shows it: hidden apps out unless asked for, sorted by label. */
internal fun visibleApps(
    apps: List<InstalledApp>,
    customizations: AppCustomizations,
    settings: SearchSettings,
): List<SearchResult.App> {
    val filtered = if (settings.showHiddenApps) {
        apps
    } else {
        apps.filterNot { customizations.isHidden(it.componentKey) }
    }
    return AppSearch.rank(filtered, "", labelOf = { customizations.labelFor(it) })
        .sortedBy { customizations.labelFor(it.app).lowercase() }
}
