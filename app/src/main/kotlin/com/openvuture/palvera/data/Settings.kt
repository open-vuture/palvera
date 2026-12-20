package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.palicons.PaliconsPack

/** Ranges that can push the UI outside the style guide are bounded here, not in the screen. */
data class Settings(
    val appearance: Appearance = Appearance(),
    val homeScreen: HomeScreenSettings = HomeScreenSettings(),
    val widgets: WidgetSettings = WidgetSettings(),
    val wallpaper: WallpaperSettings = WallpaperSettings(),
    val drawer: DrawerSettings = DrawerSettings(),
    val search: SearchSettings = SearchSettings(),
    val gestures: GestureSettings = GestureSettings(),
    val island: IslandSettings = IslandSettings(),
    val menu: MenuSettings = MenuSettings(),
    val alphabet: AlphabetSettings = AlphabetSettings(),
)

/** One entry per native widget: a shared style would be knobs meaningless to half the widgets. */
data class WidgetSettings(
    val clock: ClockSettings = ClockSettings(),
    val info: InfoWidgetSettings = InfoWidgetSettings(),
    val fonts: WidgetFontBook = WidgetFontBook(),
)

data class Appearance(
    val colorSource: ColorSource = ColorSource.Wallpaper,
    /** The accent the user picked, ARGB; only read when [colorSource] is [ColorSource.Custom]. */
    val customAccent: Int = DEFAULT_OWN_ACCENT,
    /** Only read when [colorSource] is [ColorSource.Wallpaper]. */
    val wallpaperStrength: WallpaperColourStrength = WallpaperColourStrength.Strong,
    val theme: ThemeMode = ThemeMode.FollowSystem,
    /** Icons without a monochrome layer are converted, which is lossy for detailed artwork. */
    val themedIcons: Boolean = true,
    /** Alpha-silhouette tint fallback; can turn a full-bleed legacy icon into a flat plate. */
    val tintUnthemedIcons: Boolean = true,
    /** How a themed icon is coloured. Only read when [themedIcons] is on. */
    val iconStyle: IconStyleChoice = IconStyleChoice.Solid,
    /** Icon pack package, null for each app's own; apps the pack misses keep their icon. */
    val iconPack: String? = PaliconsPack.PACKAGE,
    val iconShape: IconShape = IconShape.Block,
    /** Needs notification access; stored anyway, so the dots appear once it is granted. */
    val notificationDots: Boolean = false,
    val headingFont: FontChoice = DefaultFonts.heading,
    val bodyFont: FontChoice = DefaultFonts.text,
)

/** Stored by name, so the order may change; the pack's own shape is never taken. */
enum class IconShape(@StringRes val labelRes: Int) {
    Block(R.string.settings_icon_shape_block),
    Rounded(R.string.settings_icon_shape_rounded),
    Squircle(R.string.settings_icon_shape_squircle),
    Round(R.string.settings_icon_shape_circle),
    Teardrop(R.string.settings_icon_shape_teardrop),
    Pebble(R.string.settings_icon_shape_pebble),
    Cylinder(R.string.settings_icon_shape_cylinder),
    Arch(R.string.settings_icon_shape_arch),
    Clover(R.string.settings_icon_shape_clover),
    Cookie(R.string.settings_icon_shape_cookie),
    Hexagon(R.string.settings_icon_shape_hexagon),
    Octagon(R.string.settings_icon_shape_octagon),
    ;

    /** Only rounded squares use this; for polygon shapes it is just an estimate. */
    fun cornerRadiusPx(sizePx: Float, blockRadiusPx: Float): Float = when (this) {
        Block -> blockRadiusPx
        Rounded -> sizePx * ROUNDED_FRACTION
        Squircle, Cylinder, Arch, Hexagon, Octagon -> sizePx * SQUIRCLE_FRACTION
        Round, Teardrop, Pebble, Clover, Cookie -> sizePx / 2f
    }

    private companion object {
        /** Soft but still a square: about the corner Android's own rounded-square mask uses. */
        const val ROUNDED_FRACTION = 0.25f
        const val SQUIRCLE_FRACTION = 0.35f
    }
}

/** Every look is flat; a plate is a full colour, never a pale or dark tint of the surface. */
enum class IconStyleChoice(@StringRes val labelRes: Int) {
    /** The wallpaper accent as the plate, dark ink of its hue as the glyph. The default. */
    Solid(R.string.settings_icon_style_solid),

    /** No plate; a larger glyph in the accent straight on whatever is behind it. */
    Bare(R.string.settings_icon_style_bare),

    /** Pure black plate, the glyph in the accent. */
    InvertedBlack(R.string.settings_icon_style_black),

    /** Pure white plate, the glyph in a deep accent. */
    InvertedWhite(R.string.settings_icon_style_white),
}

enum class ColorSource(@StringRes val shortRes: Int) {
    /** Material You, derived by the system from the wallpaper. */
    Wallpaper(R.string.settings_color_source_wallpaper),

    /** One colour the user picked on the colour ring ([Appearance.customAccent]). */
    Custom(R.string.settings_color_source_own),

}

enum class WallpaperColourStrength(@StringRes val labelRes: Int, val saturationScale: Float) {
    Soft(R.string.settings_colour_strength_soft, 0.38f),
    Normal(R.string.settings_colour_strength_normal, 0.64f),
    Strong(R.string.settings_colour_strength_strong, 1f),
}

/** "Own" before a colour is picked: a calm blue. */
const val DEFAULT_OWN_ACCENT: Int = 0xFF3E7BFA.toInt()

enum class ThemeMode(@StringRes val shortRes: Int) {
    FollowSystem(R.string.settings_theme_auto),
    Light(R.string.settings_theme_light),
    Dark(R.string.settings_theme_dark),
}

/** The home screen holds widgets only. */
data class HomeScreenSettings(
    /** Whole screen only: a window is the smallest thing the platform blurs behind. */
    val blurWallpaper: Boolean = false,
    /** Hides the status bar only while in front; hiding it for other apps needs WRITE_SECURE_SETTINGS. */
    val hideStatusBar: Boolean = true,
    /** Which edge the corner button and the alphabet strip stand on; the whole menu mirrors with it. */
    val hand: Hand = Hand.Right,
)

enum class Hand(@StringRes val labelRes: Int) {
    Left(R.string.settings_hand_left),
    Right(R.string.settings_hand_right),
}

data class DrawerSettings(
    val showSearchField: Boolean = true,
    /** Off by default so the keyboard does not cover the grid; ignored unless showSearchField is on. */
    val focusSearchOnOpen: Boolean = false,
    val showLabels: Boolean = true,
    /** Icon size follows from the column count; wider windows keep the cell size and add columns. */
    val columns: Int = DEFAULT_COLUMNS,
    val spacing: DrawerSpacing = DrawerSpacing.Normal,
    val order: DrawerOrder = DrawerOrder.Name,
    /** Component keys as arranged; apps missing from it follow by name. Kept while another order is picked. */
    val customOrder: List<String> = emptyList(),
) {
    init {
        require(columns in MIN_COLUMNS..MAX_COLUMNS) { "drawer columns out of range: $columns" }
    }

    companion object {
        const val MIN_COLUMNS = 3

        /** The most a tablet offers; a phone stops at [PHONE_MAX_COLUMNS]. */
        const val MAX_COLUMNS = 8
        const val PHONE_MAX_COLUMNS = 6

        /** The style guide's 72dp cell on a 411dp phone. */
        const val DEFAULT_COLUMNS = 5
    }
}

enum class DrawerOrder(@StringRes val labelRes: Int) {
    Name(R.string.drawer_order_name),
    InstallDate(R.string.drawer_order_install_date),
    Custom(R.string.drawer_order_custom),
}

/** A share of the column, not a gap: fixed-column gaps made the steps look alike. */
enum class DrawerSpacing(@StringRes val labelRes: Int, val iconShare: Float) {
    Tight(R.string.drawer_spacing_tight, 0.68f),
    Normal(R.string.drawer_spacing_normal, 0.60f),
    Relaxed(R.string.drawer_spacing_relaxed, 0.50f),
}

data class SearchSettings(
    val searchApps: Boolean = true,
    /** Needs READ_CONTACTS, which is requested the first time this is switched on. */
    val searchContacts: Boolean = false,
    val searchWeb: Boolean = true,
    val webSearchEngine: WebSearchEngine = WebSearchEngine.Default,
    val showHiddenApps: Boolean = false,
)

enum class WebSearchEngine(@StringRes val labelRes: Int, val urlTemplate: String?) {
    /** Hands the query to whatever the system considers the web search handler. */
    Default(R.string.search_engine_default, null),
    DuckDuckGo(R.string.search_engine_duckduckgo, "https://duckduckgo.com/?q="),
    Google(R.string.search_engine_google, "https://www.google.com/search?q="),
    Startpage(R.string.search_engine_startpage, "https://www.startpage.com/sp/search?query="),
    Ecosia(R.string.search_engine_ecosia, "https://www.ecosia.org/search?q="),
}

data class GestureSettings(
    val swipeUp: GestureBinding = GestureBinding(GestureAction.OpenAppList),
    val swipeDown: GestureBinding = GestureBinding(),
    /** Starts inside the left edge band, clear of the system back gesture. */
    val edgeSwipeLeft: GestureBinding = GestureBinding(),
    val edgeSwipeRight: GestureBinding = GestureBinding(),
    /** Binding this delays the single swipe on that side until no second swipe can follow. */
    val edgeDoubleSwipeLeft: GestureBinding = GestureBinding(),
    val edgeDoubleSwipeRight: GestureBinding = GestureBinding(),
    val doubleTap: GestureBinding = GestureBinding(),
    /** Binding this delays the double tap until no third tap can follow. */
    val tripleTap: GestureBinding = GestureBinding(),
    /** A tap on the camera cutout. Unbound by default: not every device has one. */
    val cutoutTap: GestureBinding = GestureBinding(),
    /** A plain tap always opens the menu; binding this makes that tap wait the double-tap window. */
    val buttonDoubleTap: GestureBinding = GestureBinding(),
    val buttonTripleTap: GestureBinding = GestureBinding(),
    val buttonHold: GestureBinding = GestureBinding(),
    val buttonSwipeVertical: GestureBinding = GestureBinding(),
    val buttonSwipeHorizontal: GestureBinding = GestureBinding(),
    /** Double tap, the second tap held and dragged; a slider bound here owns both ends of its axis. */
    val doubleTapDragUp: GestureBinding = GestureBinding(),
    val doubleTapDragDown: GestureBinding = GestureBinding(),
    val doubleTapDragLeft: GestureBinding = GestureBinding(),
    val doubleTapDragRight: GestureBinding = GestureBinding(),
    /** A diagonal swipe in from a corner; unbound corners leave the stroke to the other gestures. */
    val cornerTopLeft: GestureBinding = GestureBinding(),
    val cornerTopRight: GestureBinding = GestureBinding(),
    val cornerBottomLeft: GestureBinding = GestureBinding(),
    val cornerBottomRight: GestureBinding = GestureBinding(),
)

/** App is part of the binding so storage can never hold a half-assigned gesture. */
data class GestureBinding(
    val action: GestureAction = GestureAction.None,
    /** Component key of the app to open. Only read when [action] is [GestureAction.OpenApp]. */
    val appKey: String? = null,
    /** Only read when [action] is [GestureAction.StartTimer]. */
    val timerMinutes: Int? = null,
) {
    val isComplete: Boolean
        get() = when (action) {
            GestureAction.OpenApp -> !appKey.isNullOrEmpty()
            GestureAction.StartTimer -> (timerMinutes ?: 0) > 0
            else -> true
        }

    /** Something to run: not None, and complete. */
    val isBound: Boolean
        get() = action != GestureAction.None && isComplete

    /** `ACTION`, `ACTION|componentKey` or `StartTimer|minutes`. A component key never contains a `|`. */
    fun encode(): String = when {
        action == GestureAction.StartTimer && timerMinutes != null -> "${action.name}|$timerMinutes"
        appKey.isNullOrEmpty() -> action.name
        else -> "${action.name}|$appKey"
    }

    companion object {
        fun decode(stored: String?, fallback: GestureBinding): GestureBinding {
            if (stored.isNullOrEmpty()) return fallback

            val separator = stored.indexOf('|')
            val name = if (separator < 0) stored else stored.substring(0, separator)
            val action = GestureAction.entries.firstOrNull { it.name == name } ?: return fallback
            val key = if (separator < 0) null else stored.substring(separator + 1).ifEmpty { null }

            if (action == GestureAction.StartTimer) return GestureBinding(action, timerMinutes = key?.toIntOrNull())
            return GestureBinding(action, key)
        }
    }
}

/** A slider follows the finger, so only a double tap and drag can carry one. */
enum class GestureAction(@StringRes val labelRes: Int, val isSlider: Boolean = false) {
    None(R.string.gesture_action_none),
    OpenAppList(R.string.gesture_action_app_list),
    OpenSearch(R.string.gesture_action_search),
    OpenSettings(R.string.gesture_action_settings),
    EditMode(R.string.gesture_action_edit),
    RandomWallpaper(R.string.gesture_action_random_wallpaper),

    ToggleTorch(R.string.gesture_action_torch),
    TorchStrength(R.string.gesture_action_torch_strength, isSlider = true),
    Volume(R.string.gesture_action_volume, isSlider = true),
    ToggleRinger(R.string.gesture_action_ringer),
    PlayPause(R.string.gesture_action_play_pause),
    NextTrack(R.string.gesture_action_next_track),
    PreviousTrack(R.string.gesture_action_previous_track),
    OpenAlarms(R.string.gesture_action_alarms),
    OpenTimers(R.string.gesture_action_timers),
    StartTimer(R.string.gesture_action_start_timer),

    /** Needs the accessibility service; the gesture popout says so while it is off. */
    LockScreen(R.string.gesture_action_lock),

    OpenApp(R.string.gesture_action_open_app),
}

/** Works the phone itself, so it can run anywhere, not only on the home screen. */
val GestureAction.isPhoneControl: Boolean
    get() = when (this) {
        GestureAction.ToggleTorch, GestureAction.TorchStrength, GestureAction.Volume, GestureAction.ToggleRinger,
        GestureAction.PlayPause, GestureAction.NextTrack, GestureAction.PreviousTrack,
        GestureAction.OpenAlarms, GestureAction.OpenTimers, GestureAction.StartTimer, GestureAction.LockScreen,
        -> true
        GestureAction.None, GestureAction.OpenAppList, GestureAction.OpenSearch, GestureAction.OpenSettings,
        GestureAction.EditMode, GestureAction.RandomWallpaper, GestureAction.OpenApp,
        -> false
    }
