package com.openvuture.palvera.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.launcher.SearchResults
import com.openvuture.palvera.ui.components.LastSeen
import com.openvuture.palvera.ui.theme.Motion
import com.openvuture.palvera.ui.theme.OverlayMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** Search as an overlay, not the app list: starts empty with keyboard up, one ranked result list. */
@Composable
fun SearchOverlay(
    visible: Boolean,
    query: String,
    results: List<SearchResult>,
    /** The query [results] answer; see [SearchResults]. */
    resultsQuery: String,
    appearanceKey: Any,
    labelFor: (SearchResult.App) -> String,
    onQueryChange: (String) -> Unit,
    onOpen: (SearchResult) -> Unit,
    onLongPressApp: (SearchResult.App) -> Unit,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(Motion.quick()),
        exit = fadeOut(Motion.leaving()),
    ) {
        val focusRequester = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        // Keyed on the flag; the explicit show covers a field that kept focus and would raise no keyboard.
        LaunchedEffect(visible) {
            if (visible) {
                focusRequester.requestFocus()
                keyboard?.show()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Palvera.wallpaper.veil.copy(alpha = Palvera.wallpaper.veilAlpha(SCRIM_ALPHA)))
                // Tapping the dimmed area dismisses. No ripple: it is a backdrop, not a button.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(Motion.entering()) { it / SLIDE_FRACTION } +
                    fadeIn(Motion.entering()),
                exit = slideOutVertically(Motion.leaving()) { it / SLIDE_FRACTION } +
                    fadeOut(Motion.leaving()),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(Palvera.space.lg),
                    verticalArrangement = Arrangement.spacedBy(Palvera.space.sm),
                ) {
                    Results(
                        results = results,
                        resultsQuery = resultsQuery,
                        appearanceKey = appearanceKey,
                        labelFor = labelFor,
                        onOpen = onOpen,
                        onLongPressApp = onLongPressApp,
                        modifier = Modifier.weight(1f, fill = false),
                    )

                    SearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        onSubmit = { results.firstOrNull()?.let(onOpen) },
                        focusRequester = focusRequester,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        textStyle = MaterialTheme.typography.bodyLarge,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun Results(
    results: List<SearchResult>,
    resultsQuery: String,
    appearanceKey: Any,
    labelFor: (SearchResult.App) -> String,
    onOpen: (SearchResult) -> Unit,
    onLongPressApp: (SearchResult.App) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (results.isEmpty()) return

    // A new query's results start at the top; see the drawer grid for why this is not a keyed list.
    val listState = rememberLazyListState()
    val scrolledFor = remember { LastSeen(resultsQuery) }
    SideEffect {
        if (scrolledFor.value != resultsQuery) {
            scrolledFor.value = resultsQuery
            listState.requestScrollToItem(0)
        }
    }

    // A Surface, not background: only a Surface sets content colour, else app names were black.
    Surface(
        modifier = modifier.heightIn(max = OverlayMetrics.maxListHeight),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(Palvera.space.sm),
            verticalArrangement = Arrangement.spacedBy(Palvera.space.xs),
        ) {
            items(results, key = { it.resultKey() }) { result ->
                SearchResultRow(
                    result = result,
                    appearanceKey = appearanceKey,
                    label = (result as? SearchResult.App)?.let(labelFor).orEmpty(),
                    onOpen = { onOpen(result) },
                    // Only apps get a long-press menu; on a contact it would give haptic feedback for nothing.
                    onLongPress = (result as? SearchResult.App)?.let { app ->
                        { onLongPressApp(app) }
                    },
                )
            }
        }
    }
}

private const val SCRIM_ALPHA = 0.55f
private const val SLIDE_FRACTION = 3
