package com.openvuture.palvera.ui

import com.openvuture.palvera.data.Settings
import com.openvuture.palvera.launcher.AppCustomizations
import com.openvuture.palvera.launcher.InstalledApp
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.launcher.WallpaperTones
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeLayouts
import com.openvuture.palvera.launcher.home.ScreenForm
import com.openvuture.palvera.ui.theme.WallpaperBrightness

/** Everything the screens read, in one snapshot so no screen sees half a state. */
data class PalveraUiState(
    val loading: Boolean = true,
    val apps: List<InstalledApp> = emptyList(),
    /** By name: every picker lists these. */
    val visibleApps: List<SearchResult.App> = emptyList(),
    /** The same apps in the order the drawer shows them. */
    val drawerApps: List<SearchResult.App> = emptyList(),
    /** Filtered for display: never written back. See [HomeLayoutController.visible]. */
    val layouts: HomeLayouts = HomeLayouts(),
    /** The shape of the window the home screen was last measured in. */
    val screenForm: ScreenForm = ScreenForm.NarrowPortrait,
    val customizations: AppCustomizations = AppCustomizations(),
    val settings: Settings = Settings(),
    val wallpaperBrightness: WallpaperBrightness = WallpaperBrightness.Mixed,
    /** The wallpaper's own colours, which the themed icons are drawn in. */
    val wallpaperTones: WallpaperTones = WallpaperTones(),
) {
    /** What this screen shows: its own grid, or the seed it starts from. */
    val grid: HomeGrid get() = layouts.activeFor(screenForm)

    /** Before the first app list arrives every icon counts as listed: all would look gone. */
    fun isListed(componentKey: String): Boolean = loading || apps.any { it.componentKey == componentKey }
}
