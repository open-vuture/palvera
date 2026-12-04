package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WebSearchEngine

fun LazyListScope.searchSection(context: SettingsContext) {
    val search = context.settings.search

    item {
        SettingsGroup(title = stringResource(R.string.search_what), icon = SettingsIcons.Search) {
            SwitchRow(
                title = stringResource(R.string.search_contacts),
                checked = search.searchContacts,
                onChange = { value ->
                    if (value && !context.hasContactPermission) {
                        context.onRequestContactPermission()
                    } else {
                        context.onChange { it.copy(search = it.search.copy(searchContacts = value)) }
                    }
                },
            )
            // Nothing hidden means nothing for it to show, so the row waits until something is.
            if (context.hiddenCount > 0) {
                SwitchRow(
                    title = stringResource(R.string.search_show_hidden),
                    checked = search.showHiddenApps,
                    onChange = { value ->
                        context.onChange { it.copy(search = it.search.copy(showHiddenApps = value)) }
                    },
                )
            }
        }
    }

    item {
        SettingsGroup(title = stringResource(R.string.search_web), icon = SettingsIcons.Globe) {
            SwitchRow(
                title = stringResource(R.string.search_offer_web),
                checked = search.searchWeb,
                onChange = { value ->
                    context.onChange { it.copy(search = it.search.copy(searchWeb = value)) }
                },
            )

            if (search.searchWeb) {
                PopoutChoice(
                    title = stringResource(R.string.search_engine),
                    options = WebSearchEngine.entries,
                    selected = search.webSearchEngine,
                    labelOf = { stringResource(it.labelRes) },
                    onSelect = { choice ->
                        context.onChange {
                            it.copy(search = it.search.copy(webSearchEngine = choice))
                        }
                    },
                )
            }
        }
    }
}
