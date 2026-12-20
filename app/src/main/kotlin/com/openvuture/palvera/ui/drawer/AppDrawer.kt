package com.openvuture.palvera.ui.drawer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.launcher.SearchResults
import com.openvuture.palvera.ui.components.AppIcon
import com.openvuture.palvera.launcher.dotKeyOf
import com.openvuture.palvera.ui.components.LocalNotifiedPackages
import com.openvuture.palvera.ui.components.LastSeen
import com.openvuture.palvera.ui.components.LocalOverlayTurnAlpha
import com.openvuture.palvera.ui.components.ReportSheetOpen
import com.openvuture.palvera.ui.components.fadesOnTurn
import com.openvuture.palvera.ui.components.rememberAppIcon
import com.openvuture.palvera.ui.search.SearchResultRow
import com.openvuture.palvera.ui.search.resultKey
import com.openvuture.palvera.ui.theme.DrawerMetrics
import com.openvuture.palvera.ui.theme.Motion
import com.openvuture.palvera.ui.components.SystemBarIconsOnVeil
import com.openvuture.palvera.ui.theme.Palvera

data class AppDrawerContent(
    val apps: List<SearchResult.App>,
    /** Contacts and the web fallback, only while a query is being typed. */
    val otherResults: List<SearchResult>,
    val query: String,
    /** The query the shown list answers, "" while it is not filtered; see [SearchResults]. */
    val resultsQuery: String,
    val labelFor: (SearchResult.App) -> String,
    val appearanceKey: Any,
    val iconSize: Dp,
    /** Upright phone column width; wider windows add columns (see rememberDrawerGrid). */
    val pitch: Dp,
    val showLabels: Boolean,
    val showSearchField: Boolean,
    val focusSearchOnOpen: Boolean,
)

data class AppDrawerActions(
    val onQueryChange: (String) -> Unit,
    val onLaunch: (SearchResult.App) -> Unit,
    val onOpen: (SearchResult) -> Unit,
    val onLongPress: (SearchResult.App) -> Unit,
    val onOpenSettings: () -> Unit,
)

/** Not a ModalBottomSheet: the panel must sit wherever the finger has dragged it. */
@Composable
fun AppDrawer(
    state: AppDrawerState,
    content: AppDrawerContent,
    actions: AppDrawerActions,
) {
    ReportSheetOpen("drawer", state.isVisible)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val topGap = rememberDrawerTopGap()

        // Panel and grid stay composed: composing them at swipe start caused the hitch.
        if (state.isVisible) {
            SystemBarIconsOnVeil(darkIcons = Palvera.wallpaper.veilIsLight)
            val veilAlpha = Palvera.wallpaper.veilAlpha(SCRIM_ALPHA)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = state.progress * veilAlpha }
                    .background(Palvera.wallpaper.veil)
                    // Tapping above the panel closes it; a backdrop, so no ripple.
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = state::close,
                    ),
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(maxHeight - topGap)
                .onSizeChanged { state.travelPx = it.height.toFloat() }
                .graphicsLayer { translationY = (1f - state.progress) * size.height }
                // The panel is the drawer's content; the scrim and the blur under it are its veil.
                .fadesOnTurn(LocalOverlayTurnAlpha.current),
            // Bottom corners square: a curve there would show wallpaper slivers.
            shape = MaterialTheme.shapes.large.copy(
                bottomStart = CornerSize(0f),
                bottomEnd = CornerSize(0f),
            ),
            // Light theme: the grid stands on the veil itself; near-white surface read muddled.
            color = (if (Palvera.wallpaper.veilIsLight) Palvera.wallpaper.veil else MaterialTheme.colorScheme.surface).copy(alpha = DrawerMetrics.PANEL_ALPHA),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            DrawerBody(state, content, actions)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerBody(
    state: AppDrawerState,
    content: AppDrawerContent,
    actions: AppDrawerActions,
) {
    val gridState = rememberLazyGridState()

    // Created only when used: an unattached requester throws on focus.
    val wantsFocus = content.showSearchField && content.focusSearchOnOpen
    val focusRequester = remember(wantsFocus) { if (wantsFocus) FocusRequester() else null }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Raise the keyboard on full extension, not on composition, or it pops mid-drag.
    LaunchedEffect(wantsFocus, state.isOpen) {
        if (wantsFocus && state.isOpen) {
            focusRequester?.requestFocus()
            keyboard?.show()
        }
    }

    // Hide on gone, not on below-full, or overscroll bounces flicker the keyboard.
    LaunchedEffect(state.isVisible) {
        if (!state.isVisible) {
            keyboard?.hide()
            focusManager.clearFocus()
            // The next open starts at the top of the list, wherever this one was left.
            gridState.scrollToItem(0)
        }
    }

    // New results scroll to top, keyed on the answered query; requested before measure.
    val scrolledFor = remember { LastSeen(content.resultsQuery) }
    SideEffect {
        if (scrolledFor.value != content.resultsQuery) {
            scrolledFor.value = content.resultsQuery
            gridState.requestScrollToItem(0)
        }
    }

    // adjustNothing window: the panel keeps its content clear of the IME itself.
    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        DrawerHandle(state)

        if (content.showSearchField) {
            DrawerSearchBar(
                focusRequester = focusRequester,
                query = content.query,
                onQueryChange = actions.onQueryChange,
                onSubmit = { content.apps.firstOrNull()?.let(actions.onLaunch) },
                onOpenSettings = actions.onOpenSettings,
                modifier = Modifier.padding(
                    start = Palvera.space.sm,
                    end = Palvera.space.lg,
                    bottom = Palvera.space.sm,
                ),
            )
        }

        if (content.apps.isEmpty() && content.otherResults.isEmpty()) {
            EmptyState(searching = content.query.isNotEmpty())
            return@Column
        }

        // Stretch overscroll eats the leftover scroll, so the grid could not pull the panel shut.
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val grid = rememberDrawerGrid(
            width = maxWidth - Palvera.space.lg * 2,
            pitch = content.pitch,
            iconSize = content.iconSize,
        )
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(grid.columns),
            modifier = Modifier
                .fillMaxSize()
                .drawerNestedScroll(state),
            contentPadding = PaddingValues(
                start = Palvera.space.lg,
                end = Palvera.space.lg,
                // The first row sits clear of the search field rather than tucked under it.
                top = DrawerMetrics.gridTopPadding,
                bottom = Palvera.space.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(grid.rowGap),
        ) {
            items(content.apps, key = { "app:${it.app.componentKey}" }) { result ->
                val notified = dotKeyOf(result.app.componentKey) in LocalNotifiedPackages.current
                DrawerEntry(
                    dot = MaterialTheme.colorScheme.primary.takeIf { notified },
                    result = result,
                    label = content.labelFor(result),
                    appearanceKey = content.appearanceKey,
                    iconSize = content.iconSize,
                    showLabel = content.showLabels,
                    onLaunch = { actions.onLaunch(result) },
                    onLongPress = { actions.onLongPress(result) },
                )
            }

            // Contacts and web fallback are full-width rows, as in the search overlay.
            items(
                items = content.otherResults,
                key = { it.resultKey() },
                span = { GridItemSpan(maxLineSpan) },
            ) { result ->
                // Row gap follows icon settings; text rows keep at least the list gap.
                Box(modifier = Modifier.padding(top = (Palvera.space.md - grid.rowGap).coerceAtLeast(0.dp))) {
                    SearchResultRow(
                        result = result,
                        appearanceKey = content.appearanceKey,
                        onOpen = { actions.onOpen(result) },
                    )
                }
            }
        }
        }
        }
    }
}

@Composable
private fun DrawerEntry(
    dot: Color?,
    result: SearchResult.App,
    label: String,
    appearanceKey: Any,
    iconSize: Dp,
    showLabel: Boolean,
    onLaunch: () -> Unit,
    onLongPress: () -> Unit,
) {
    val icon = rememberAppIcon(result.app.componentKey, iconSize, appearanceKey)

    // Icons may miss the cache on first paint; fading in beats popping.
    val appeared by animateFloatAsState(
        targetValue = if (icon != null) 1f else 0f,
        animationSpec = Motion.quick(),
        label = "iconAppear",
    )

    AppIcon(
        label = label,
        icon = icon,
        iconSize = iconSize,
        onClick = onLaunch,
        onLongClick = onLongPress,
        labelOnWallpaper = false,
        showLabel = showLabel,
        // A hidden name keeps its line so spacing stays even.
        keepLabelSlot = true,
        dot = dot,
        modifier = Modifier
            .fillMaxWidth()
            // Columns sit edge to edge, so this inset is what keeps two long names apart.
            .padding(horizontal = Palvera.space.xs)
            .alpha(appeared),
    )
}

@Composable
private fun EmptyState(searching: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Palvera.space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(if (searching) R.string.drawer_empty_search_title else R.string.drawer_empty_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(if (searching) R.string.drawer_empty_search_hint else R.string.drawer_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Palvera.space.sm),
        )
    }
}

/** Light, so the blurred wallpaper still reads as the user's own. */
private const val SCRIM_ALPHA = 0.28f
