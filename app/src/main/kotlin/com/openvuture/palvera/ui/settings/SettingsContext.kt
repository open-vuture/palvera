package com.openvuture.palvera.ui.settings

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.openvuture.palvera.R
import com.openvuture.palvera.data.IconShape
import com.openvuture.palvera.data.IconStyleChoice
import com.openvuture.palvera.data.Settings
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.launcher.IconPack
import com.openvuture.palvera.launcher.InstalledApp
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.launcher.live.TransitionPlayer
import com.openvuture.palvera.launcher.svg.LucideIcon
import com.openvuture.palvera.ui.DepthState
import com.openvuture.palvera.ui.FontTarget
import com.openvuture.palvera.ui.menu.MenuIcons

/** Everything a settings section reads and writes, so a section takes one parameter. */
data class SettingsContext(
    val settings: Settings,
    val apps: List<SearchResult.App>,
    val hiddenCount: Int,
    val hasContactPermission: Boolean,
    val onChange: ((Settings) -> Settings) -> Unit,
    val onRequestContactPermission: () -> Unit,
    val icons: IconSetup,
    val labelForKey: (String) -> String,
    val wallpaper: WallpaperActions,
    val island: IslandSetup,
    /** Opens the document picker for an SVG; the result switches the button to it. */
    val onImportMenuGlyph: () -> Unit,
    val ownMenuGlyph: ImageVector?,
    val lucide: LucideAccess,
    /** Opens the document picker for a TTF or OTF; the imported font is selected for the target. */
    val onUploadFont: (FontTarget) -> Unit,
    /** Deletes an uploaded font by id, after the picker asked. */
    val onDeleteFont: (String) -> Unit,
    val onOpenSystemSettings: () -> Unit,
    val about: AboutSetup,
)

/** Lets the pack picker open over settings instead of replacing them. */
data class IconSetup(
    /** The pack every icon is drawn from, by name, or null for each app's own. */
    val packLabel: String?,
    /** A few of the user's own apps, favourites first, for every preview of an icon setting. */
    val previewApps: List<InstalledApp>,
    val packs: suspend () -> List<IconPack>,
    /** [previewApps] as a pack draws them; null is each app's own icon. Not for the main thread. */
    val packSamples: suspend (packPackage: String?, sizePx: Int) -> List<Bitmap>,
    val onPickPack: (String?) -> Unit,
    /** The first preview app cut to a shape that is not saved yet. Null until it can be drawn. */
    val shapeSample: suspend (IconShape, sizePx: Int) -> Bitmap?,
    val styleSample: suspend (IconStyleChoice, sizePx: Int) -> Bitmap?,
)

/** The Lucide set for the corner button's picker; the catalog lives outside `ui/`. */
data class LucideAccess(
    val chosen: ImageVector?,
    val search: suspend (String) -> List<LucideIcon>,
    val vectorOf: suspend (LucideIcon) -> ImageVector?,
)

/** The switch must send the user to Android's settings; grants are re-read when the screen shows. */
data class IslandSetup(
    val isServiceEnabled: Boolean,
    val hasNotificationAccess: Boolean,
    val onOpenServiceSettings: () -> Unit,
    /** The same screen the media player's notice sends them to. */
    val onRequestNotificationAccess: () -> Unit,
    /** One handle: a separate write and start race, and the service would read the old value and stop. */
    val onEnabledChanged: (Boolean) -> Unit,
)

/** Grouped: file copies and thumbnails do not belong on every section's signature. */
data class WallpaperActions(
    /** Opens the system photo picker; what is picked joins [WallpaperOrientation]'s library. Owned by the activity, which can launch it. */
    val onAdd: (WallpaperOrientation) -> Unit,
    /** Puts a picture up on [WallpaperTarget]; the controller confirms or reports the failure. */
    val onSet: (id: String, target: WallpaperTarget) -> Unit,
    val onRefit: (WallpaperEntry) -> Unit,
    /** Deletes a picture by id, with its files and home layout, after the fit dialog asked. */
    val onDelete: (id: String) -> Unit,
    val onChange: ((WallpaperSettings) -> WallpaperSettings) -> Unit,
    /** Reads a stored picture back. Not for the main thread. */
    val thumbnail: suspend (id: String, longestEdge: Int) -> Bitmap?,
    /** What a wallpaper of each orientation is drawn at, so a preview has the shape it will really have. */
    val canvasFor: (WallpaperOrientation) -> Pair<Int, Int>,
    /** Whether Palvera's live wallpaper is up, and the system preview that turns it on. */
    val liveActive: Boolean,
    val onLiveWallpaper: () -> Unit,
    val onTurnOffLive: () -> Unit,
    val depth: DepthState,
    val onRecomputeDepth: () -> Unit,
    /** Asks for notifications if they are not allowed yet, so preparing pictures can show its progress. */
    val onAskNotifications: () -> Unit,
    val playTransition: TransitionPlayer,
)

/** One screen per thing to change; root tiles show the title alone. */
enum class SettingsSection(
    @StringRes val titleRes: Int,
    val icon: ImageVector,
    /** Widgets are not in the root: their options live at the widget itself. */
    val inRoot: Boolean = true,
    @StringRes val badgeRes: Int? = null,
    /** The page Back returns to; null for a page of the root. */
    val parent: SettingsSection? = null,
) {
    HomeScreen(R.string.settings_section_home, SettingsIcons.Home),
    Menu(R.string.settings_section_menu, MenuIcons.Dots),
    Wallpaper(R.string.settings_section_wallpaper, SettingsIcons.Wallpaper),
    // Still a first, rough cut: said on its page so nobody takes it for finished.
    Island(R.string.island_title, SettingsIcons.Island, badgeRes = R.string.settings_badge_experimental),
    Appearance(R.string.settings_section_appearance, SettingsIcons.Palette),
    Drawer(R.string.settings_section_drawer, SettingsIcons.Drawer),
    Search(R.string.common_search, SettingsIcons.Search),
    Gestures(R.string.settings_section_gestures, SettingsIcons.Gestures),

    /** Not a page of its own: opens Android's settings, the last stop for what the launcher does not hold. */
    System(R.string.settings_section_system, SettingsIcons.System),

    /** The version, settings as a file, a reset and support; always the last entry. */
    About(R.string.settings_section_about, SettingsIcons.Info),

    /** One orientation's pictures and videos, full screen, reached from the Wallpaper page. */
    PortraitGallery(R.string.wallpaper_orientation_portrait, SettingsIcons.Portrait, inRoot = false, parent = Wallpaper),
    LandscapeGallery(R.string.wallpaper_orientation_landscape, SettingsIcons.Landscape, inRoot = false, parent = Wallpaper),
    Transitions(R.string.wallpaper_transitions, SettingsIcons.Transitions, inRoot = false, parent = Wallpaper),
    Slideshow(R.string.wallpaper_slideshow, SettingsIcons.Slideshow, badgeRes = R.string.settings_badge_experimental, inRoot = false, parent = Wallpaper),
    DrawerOrder(R.string.drawer_arrange, SettingsIcons.Drawer, inRoot = false, parent = Drawer),
}
