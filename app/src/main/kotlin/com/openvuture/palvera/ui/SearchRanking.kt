package com.openvuture.palvera.ui

import com.openvuture.palvera.data.DrawerOrder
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

/** The app list as pickers show it: hidden apps out unless asked for, sorted by label. */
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

/** By name always breaks ties, so apps installed in one go and apps not yet arranged stay findable. */
internal fun inDrawerOrder(
    apps: List<SearchResult.App>,
    order: DrawerOrder,
    customOrder: List<String>,
    labelOf: (SearchResult.App) -> String,
): List<SearchResult.App> {
    val byName = apps.sortedBy { labelOf(it).lowercase() }
    return when (order) {
        DrawerOrder.Name -> byName
        // Newest first: the app just installed is the one being looked for.
        DrawerOrder.InstallDate -> byName.sortedByDescending { it.app.installedAt }
        DrawerOrder.Custom -> {
            val position = customOrder.withIndex().associate { (index, key) -> key to index }
            byName.sortedBy { position[it.app.componentKey] ?: Int.MAX_VALUE }
        }
    }
}

/** [shown] as just arranged, put back into [stored]: keys not shown now (hidden apps) keep their places. */
internal fun arranged(stored: List<String>, shown: List<String>): List<String> {
    val shownSet = shown.toSet()
    val next = shown.iterator()
    val merged = stored.map { key -> if (key in shownSet && next.hasNext()) next.next() else key }
    val placed = merged.toSet()
    return merged + shown.filterNot { it in placed }
}

