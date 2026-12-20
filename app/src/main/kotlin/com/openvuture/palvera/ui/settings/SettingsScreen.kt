package com.openvuture.palvera.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.ui.components.LocalOverlayTurnAlpha
import com.openvuture.palvera.ui.components.ReportSheetOpen
import com.openvuture.palvera.ui.components.SystemBarIconsOnVeil
import com.openvuture.palvera.ui.components.fadesOnTurn
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.SettingsMetrics

/** Settings as a root menu of sections, two levels deep at most; no general back stack. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    context: SettingsContext,
    appearanceKey: Any,
    section: SettingsSection?,
    onNavigate: (SettingsSection?) -> Unit,
    onClose: () -> Unit,
    /** Whether the wallpaper behind is blurred: without it the veil has to be darker. */
    blurAvailable: Boolean,
    /** How far settings have come in, 0 to 1. Read in a layer block only. */
    progress: () -> Float,
) {
    // Back leaves the section, then the screen, rather than dropping onto home from two levels down.
    fun up() {
        if (section != null) onNavigate(section.parent) else onClose()
    }

    BackHandler { up() }
    SystemBarIconsOnVeil(darkIcons = Palvera.wallpaper.veilIsLight)
    ReportSheetOpen("settings", true)

    // Settings wear their own calm charcoal over the veil; see SettingsColors.
    SettingsColors {
        // Blurred wallpaper under a dark veil; the scheme background is transparent, so the veil reads.
        val veil = Palvera.wallpaper.veil.copy(
            alpha = Palvera.wallpaper.veilAlpha(if (blurAvailable) SettingsMetrics.VEIL_BLURRED else SettingsMetrics.VEIL_UNBLURRED),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress() }
                .background(veil),
        )

        // Each level opens at its top on a hero plate; the root list is kept, so returning restores it.
        val rootList = rememberLazyListState()
        key(section) {
            val listState = if (section == null) rootList else rememberLazyListState()
            val heroGone by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
            val gallery = when (section) {
                SettingsSection.PortraitGallery -> WallpaperOrientation.Portrait
                SettingsSection.LandscapeGallery -> WallpaperOrientation.Landscape
                else -> null
            }
            val title = stringResource(section?.titleRes ?: R.string.app_name)
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                // The veil above stays through a turn; only the page fades aside.
                modifier = Modifier.fillMaxSize().fadesOnTurn(LocalOverlayTurnAlpha.current),
                topBar = {
                    // The bar stands on the veil, not on a card, so it takes the ink for free text.
                    TopAppBar(
                        // A gallery has no hero: its name stands in the bar from the start, Add beside it.
                        title = { if (heroGone || gallery != null) Text(title) },
                        actions = { gallery?.let { orientation -> GalleryAddButton { context.wallpaper.onAdd(orientation) } } },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent,
                            titleContentColor = Palvera.wallpaper.onVeil,
                            navigationIconContentColor = Palvera.wallpaper.onVeil,
                        ),
                        navigationIcon = {
                            IconButton(onClick = { up() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                            }
                        },
                    )
                },
            ) { padding ->
                // A gallery is a grid of pictures, not a list of cards.
                if (gallery != null) {
                    WallpaperGallery(context, gallery, listState, Modifier.padding(padding))
                    return@Scaffold
                }

                if (section == SettingsSection.Transitions) {
                    TransitionsPage(context, title, listState, Modifier.padding(padding))
                    return@Scaffold
                }

                if (section == SettingsSection.DrawerOrder) {
                    DrawerOrderPage(context, appearanceKey, Modifier.padding(padding))
                    return@Scaffold
                }

                // Every gesture carries an app picker, which needs a screen of its own rather than a row.
                if (section == SettingsSection.Gestures) {
                    GestureSettingsScreen(
                        context = context,
                        appearanceKey = appearanceKey,
                        title = title,
                        listState = listState,
                        modifier = Modifier.padding(padding),
                    )
                    return@Scaffold
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(
                        top = Palvera.space.sm,
                        bottom = Palvera.space.xxl,
                    ),
                ) {
                    item { SettingsHero(title, logo = section == null, badge = section?.badgeRes?.let { stringResource(it) }, icon = section?.icon) }
                    when (section) {
                        null -> items(SettingsSection.entries.filter { it.inRoot }) { entry ->
                            // The island off: its page would be nearly empty, so the tile explains it and turns it on instead.
                            var explaining by rememberSaveable { mutableStateOf(false) }
                            val islandOff = entry == SettingsSection.Island && !context.settings.island.enabled
                            SectionTile(
                                title = stringResource(entry.titleRes),
                                value = null,
                                icon = entry.icon,
                                experimental = entry.badgeRes != null,
                                modifier = if (entry == SettingsSection.Island) {
                                    val state = stringResource(if (islandOff) R.string.common_off else R.string.common_on)
                                    Modifier.semantics { stateDescription = state }
                                } else {
                                    Modifier
                                },
                                onClick = {
                                    when {
                                        entry == SettingsSection.System -> context.onOpenSystemSettings()
                                        islandOff -> explaining = true
                                        else -> onNavigate(entry)
                                    }
                                },
                            )
                            if (explaining) {
                                FeaturePopout(
                                    title = stringResource(R.string.island_show),
                                    explanation = islandExplanation(context),
                                    isOn = false,
                                    onTurnOn = { context.enableIsland(true) },
                                    onTurnOff = null,
                                    onDismiss = { explaining = false },
                                )
                            }
                        }

                        SettingsSection.HomeScreen -> homeScreenSection(context)
                        SettingsSection.Menu -> menuSection(context, appearanceKey)
                        SettingsSection.Wallpaper -> wallpaperSection(context, onOpenPage = onNavigate)
                        SettingsSection.Slideshow -> slideshowSection(context)
                        SettingsSection.Island -> islandSection(context)
                        SettingsSection.Appearance -> appearanceSection(context, appearanceKey)
                        SettingsSection.Drawer -> drawerSection(context, appearanceKey, onOpenPage = onNavigate)
                        SettingsSection.Search -> searchSection(context)
                        SettingsSection.Gestures -> Unit
                        SettingsSection.System -> Unit
                        SettingsSection.About -> palveraSection(context)
                        SettingsSection.PortraitGallery, SettingsSection.LandscapeGallery, SettingsSection.Transitions, SettingsSection.DrawerOrder -> Unit
                    }
                }
            }
        }
    }
}

