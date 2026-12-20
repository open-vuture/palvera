package com.openvuture.palvera.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.math.roundToInt
import androidx.datastore.preferences.core.stringSetPreferencesKey

/** Every fallback is the data class's own default, never a repeated literal; values clamped on read. */
private val defaults = Settings()

internal fun Preferences.toSettings(): Settings = Settings(
    appearance = readAppearance(),
    homeScreen = readHomeScreen(),
    widgets = WidgetSettings(clock = readClock(), info = readInfoWidgets(), fonts = readWidgetFonts()),
    wallpaper = readWallpaper(),
    drawer = readDrawer(),
    search = readSearch(),
    gestures = readGestures(),
    island = readIsland(),
    menu = readMenu(),
    alphabet = readAlphabet(),
)

internal fun MutablePreferences.putSettings(settings: Settings) {
    writeAppearance(settings.appearance)
    writeHomeScreen(settings.homeScreen)
    writeClock(settings.widgets.clock)
    writeInfoWidgets(settings.widgets.info)
    writeWidgetFonts(settings.widgets.fonts, settings.wallpaper)
    writeWallpaper(settings.wallpaper)
    writeDrawer(settings.drawer)
    writeSearch(settings.search)
    writeGestures(settings.gestures)
    writeIsland(settings.island)
    writeMenu(settings.menu)
    writeAlphabet(settings.alphabet)
}

private fun Preferences.readAppearance() = Appearance(
    colorSource = enumOr(this[COLOR_SOURCE], defaults.appearance.colorSource),
    // Opaque always: an imported value with alpha would let the wallpaper through every plate.
    customAccent = this[CUSTOM_ACCENT]?.let { it or OPAQUE_ALPHA } ?: defaults.appearance.customAccent,
    wallpaperStrength = enumOr(this[WALLPAPER_STRENGTH], defaults.appearance.wallpaperStrength),
    theme = enumOr(this[THEME_MODE], defaults.appearance.theme),
    themedIcons = this[THEMED_ICONS] ?: defaults.appearance.themedIcons,
    tintUnthemedIcons = this[TINT_UNTHEMED] ?: defaults.appearance.tintUnthemedIcons,
    notificationDots = this[NOTIFICATION_DOTS] ?: defaults.appearance.notificationDots,
    // Never written means the default pack; written empty means the user chose each app's own icon.
    iconPack = (this[ICON_PACK] ?: defaults.appearance.iconPack)?.ifEmpty { null },
    iconShape = enumOr(this[ICON_OUTLINE], defaults.appearance.iconShape),
    iconStyle = enumOr(this[ICON_STYLE], defaults.appearance.iconStyle),
    headingFont = FontChoice.decode(this[HEADING_FONT], defaults.appearance.headingFont),
    bodyFont = FontChoice.decode(this[BODY_FONT], defaults.appearance.bodyFont),
)

private fun MutablePreferences.writeAppearance(appearance: Appearance) {
    this[COLOR_SOURCE] = appearance.colorSource.name
    this[CUSTOM_ACCENT] = appearance.customAccent
    this[WALLPAPER_STRENGTH] = appearance.wallpaperStrength.name
    this[THEME_MODE] = appearance.theme.name
    this[THEMED_ICONS] = appearance.themedIcons
    this[TINT_UNTHEMED] = appearance.tintUnthemedIcons
    this[NOTIFICATION_DOTS] = appearance.notificationDots
    this[ICON_PACK] = appearance.iconPack.orEmpty()
    this[ICON_OUTLINE] = appearance.iconShape.name
    this[ICON_STYLE] = appearance.iconStyle.name
    this[HEADING_FONT] = appearance.headingFont.encode()
    this[BODY_FONT] = appearance.bodyFont.encode()
}

private fun Preferences.readHomeScreen() = HomeScreenSettings(
    blurWallpaper = this[BLUR_WALLPAPER] ?: defaults.homeScreen.blurWallpaper,
    hideStatusBar = this[HIDE_STATUS_BAR] ?: defaults.homeScreen.hideStatusBar,
    hand = enumOr(this[HAND], defaults.homeScreen.hand),
)

private fun MutablePreferences.writeHomeScreen(home: HomeScreenSettings) {
    this[BLUR_WALLPAPER] = home.blurWallpaper
    this[HIDE_STATUS_BAR] = home.hideStatusBar
    this[HAND] = home.hand.name
}

private fun Preferences.readClock() = ClockSettings(
    face = enumOr(this[CLOCK_FACE], defaults.widgets.clock.face),
    timeScale = (this[CLOCK_TIME_SCALE] ?: defaults.widgets.clock.timeScale)
        .coerceIn(ClockSettings.MIN_TIME_SCALE, ClockSettings.MAX_TIME_SCALE),
    alignment = enumOr(this[CLOCK_ALIGNMENT], defaults.widgets.clock.alignment),
    hourFormat = enumOr(this[CLOCK_HOUR_FORMAT], defaults.widgets.clock.hourFormat),
    showSeconds = this[CLOCK_SECONDS] ?: defaults.widgets.clock.showSeconds,
    showDate = this[CLOCK_SHOW_DATE] ?: defaults.widgets.clock.showDate,
    datePreset = enumOr(this[CLOCK_DATE_PRESET], defaults.widgets.clock.datePreset),
    customDatePattern = this[CLOCK_DATE_PATTERN] ?: defaults.widgets.clock.customDatePattern,
    dateUppercase = this[CLOCK_DATE_UPPERCASE] ?: defaults.widgets.clock.dateUppercase,
    accent = enumOr(this[CLOCK_ACCENT], defaults.widgets.clock.accent),
    // Blank means no app, which is not the same as never having been set.
    tap = this[CLOCK_TAP_APP]?.takeIf { it.isNotEmpty() }?.let { GestureBinding(GestureAction.OpenApp, it) }
        ?: defaults.widgets.clock.tap,
)

private fun MutablePreferences.writeClock(clock: ClockSettings) {
    this[CLOCK_FACE] = clock.face.name
    this[CLOCK_TIME_SCALE] = clock.timeScale
    this[CLOCK_ALIGNMENT] = clock.alignment.name
    this[CLOCK_HOUR_FORMAT] = clock.hourFormat.name
    this[CLOCK_SECONDS] = clock.showSeconds
    this[CLOCK_SHOW_DATE] = clock.showDate
    this[CLOCK_DATE_PRESET] = clock.datePreset.name
    this[CLOCK_DATE_PATTERN] = clock.customDatePattern
    this[CLOCK_DATE_UPPERCASE] = clock.dateUppercase
    this[CLOCK_ACCENT] = clock.accent.name
    // The shared clock is only read to seed old widgets; it never held more than an app.
    this[CLOCK_TAP_APP] = clock.tap.appKey.takeIf { clock.tap.action == GestureAction.OpenApp }.orEmpty()
}

private fun Preferences.readWallpaper(): WallpaperSettings {
    val entries = WallpaperSettings.decode(this[WALLPAPER_ENTRIES] ?: emptySet())

    return WallpaperSettings(
        entries = entries,
        // The picture file can vanish while the launcher is not running, so a stale id is dropped here.
        currentId = this[WALLPAPER_CURRENT]?.takeIf { id -> entries.any { it.id == id } },
        landscapeId = this[WALLPAPER_LANDSCAPE]?.takeIf { id -> entries.any { it.id == id } },
        target = enumOr(this[WALLPAPER_TARGET], defaults.wallpaper.target),
        trigger = enumOr(this[WALLPAPER_TRIGGER], defaults.wallpaper.trigger),
        interval = enumOr(this[WALLPAPER_INTERVAL], defaults.wallpaper.interval),
        shuffle = this[WALLPAPER_SHUFFLE] ?: defaults.wallpaper.shuffle,
        includeLive = this[WALLPAPER_INCLUDE_LIVE] ?: defaults.wallpaper.includeLive,
        newOnTurn = this[WALLPAPER_NEW_ON_TURN] ?: defaults.wallpaper.newOnTurn,
        shownPortrait = this[WALLPAPER_SHOWN_PORTRAIT] ?: defaults.wallpaper.shownPortrait,
        shownLandscape = this[WALLPAPER_SHOWN_LANDSCAPE] ?: defaults.wallpaper.shownLandscape,
        lastChangedAt = this[WALLPAPER_LAST_CHANGED] ?: defaults.wallpaper.lastChangedAt,
        depthEffect = this[WALLPAPER_DEPTH] ?: defaults.wallpaper.depthEffect,
        transitions = readTransitions(),
        turnSensitivity = enumOr(this[WALLPAPER_TURN_SENSITIVITY], defaults.wallpaper.turnSensitivity),
        homeWallpaperId = this[WALLPAPER_HOME_ID] ?: defaults.wallpaper.homeWallpaperId,
        // Older builds did not record it; the current picture is the best guess for them.
        homeEntryId = (this[WALLPAPER_HOME_ENTRY] ?: this[WALLPAPER_CURRENT])
            ?.takeIf { id -> entries.any { it.id == id } },
    )
}

private fun MutablePreferences.writeWallpaper(wallpaper: WallpaperSettings) {
    this[WALLPAPER_ENTRIES] = wallpaper.encode()
    this[WALLPAPER_CURRENT] = wallpaper.currentId.orEmpty()
    this[WALLPAPER_LANDSCAPE] = wallpaper.landscapeId.orEmpty()
    this[WALLPAPER_TARGET] = wallpaper.target.name
    this[WALLPAPER_TRIGGER] = wallpaper.trigger.name
    this[WALLPAPER_INTERVAL] = wallpaper.interval.name
    this[WALLPAPER_SHUFFLE] = wallpaper.shuffle
    this[WALLPAPER_INCLUDE_LIVE] = wallpaper.includeLive
    this[WALLPAPER_NEW_ON_TURN] = wallpaper.newOnTurn
    this[WALLPAPER_SHOWN_PORTRAIT] = wallpaper.shownPortrait
    this[WALLPAPER_SHOWN_LANDSCAPE] = wallpaper.shownLandscape
    this[WALLPAPER_LAST_CHANGED] = wallpaper.lastChangedAt
    this[WALLPAPER_DEPTH] = wallpaper.depthEffect
    remove(LEGACY_WALLPAPER_OUTLINE)
    writeTransitions(wallpaper.transitions)
    this[WALLPAPER_TURN_SENSITIVITY] = wallpaper.turnSensitivity.name
    this[WALLPAPER_HOME_ID] = wallpaper.homeWallpaperId
    this[WALLPAPER_HOME_ENTRY] = wallpaper.homeEntryId.orEmpty()
}

private fun Preferences.readTransitions(): TransitionChoice {
    val stored = this[WALLPAPER_FX_OFF]?.mapNotNull { name -> TransitionEffect.entries.firstOrNull { it.name == name } }?.toSet()
    return TransitionChoice(
        effectsOff = (stored ?: (defaults.wallpaper.transitions.effectsOff + legacyOutlineOff())) + outlineSwitchedOff(),
        speed = enumOr(this[WALLPAPER_TRANSITION_SPEED], defaults.wallpaper.transitions.speed),
    )
}

/** An outline switched off on its own stays off now that the depth effect carries it. */
private fun Preferences.outlineSwitchedOff(): Set<TransitionEffect> =
    if (this[LEGACY_WALLPAPER_OUTLINE] == false) {
        TransitionKind.entries.filter { it.needsOutline }.flatMap { TransitionEffect.of(it) }.toSet()
    } else {
        emptySet()
    }

/** Up to 0.6.1 one subject style and one background could be chosen: everything else of its group is off. */
private fun Preferences.legacyOutlineOff(): Set<TransitionEffect> {
    fun othersThan(stored: String?, group: TransitionGroup): List<TransitionEffect> {
        val chosen = TransitionEffect.of(TransitionKind.Depth, group).firstOrNull { it.name == stored } ?: return emptyList()
        return TransitionEffect.of(TransitionKind.Depth, group) - chosen
    }
    return (othersThan(this[LEGACY_OUTLINE_STYLE], TransitionGroup.Subject) + othersThan(this[LEGACY_OUTLINE_REVEAL], TransitionGroup.Background)).toSet()
}

private fun MutablePreferences.writeTransitions(transitions: TransitionChoice) {
    this[WALLPAPER_FX_OFF] = transitions.effectsOff.map { it.name }.toSet()
    this[WALLPAPER_TRANSITION_SPEED] = transitions.speed.name
    remove(LEGACY_OUTLINE_STYLE)
    remove(LEGACY_OUTLINE_REVEAL)
}

private fun Preferences.readDrawer() = DrawerSettings(
    showSearchField = this[DRAWER_SEARCH_FIELD] ?: defaults.drawer.showSearchField,
    focusSearchOnOpen = this[DRAWER_FOCUS_SEARCH] ?: defaults.drawer.focusSearchOnOpen,
    showLabels = this[DRAWER_LABELS] ?: defaults.drawer.showLabels,
    columns = (this[DRAWER_COLUMNS] ?: this[LEGACY_DRAWER_ICON_SCALE]?.let(::columnsForLegacyScale) ?: defaults.drawer.columns)
        .coerceIn(DrawerSettings.MIN_COLUMNS, DrawerSettings.MAX_COLUMNS),
    spacing = this[DRAWER_SPACING]?.let { name -> DrawerSpacing.entries.firstOrNull { it.name == name } }
        ?: this[LEGACY_DRAWER_ICON_SPACING]?.let(::spacingForLegacyFactor)
        ?: defaults.drawer.spacing,
    order = enumOr(this[DRAWER_ORDER], defaults.drawer.order),
    customOrder = Favourites.decode(this[DRAWER_CUSTOM_ORDER]),
)

/** The old size slider was a multiplier on a 72dp cell, five of which fill a phone. */
internal fun columnsForLegacyScale(scale: Float): Int =
    (DrawerSettings.DEFAULT_COLUMNS / scale).roundToInt().coerceIn(DrawerSettings.MIN_COLUMNS, DrawerSettings.MAX_COLUMNS)

internal fun spacingForLegacyFactor(factor: Float): DrawerSpacing = when {
    factor < LEGACY_TIGHT_BELOW -> DrawerSpacing.Tight
    factor > LEGACY_RELAXED_ABOVE -> DrawerSpacing.Relaxed
    else -> DrawerSpacing.Normal
}

private const val LEGACY_TIGHT_BELOW = 0.75f
private const val LEGACY_RELAXED_ABOVE = 1.5f

private fun MutablePreferences.writeDrawer(drawer: DrawerSettings) {
    this[DRAWER_SEARCH_FIELD] = drawer.showSearchField
    this[DRAWER_FOCUS_SEARCH] = drawer.focusSearchOnOpen
    this[DRAWER_LABELS] = drawer.showLabels
    this[DRAWER_COLUMNS] = drawer.columns
    this[DRAWER_SPACING] = drawer.spacing.name
    this[DRAWER_ORDER] = drawer.order.name
    this[DRAWER_CUSTOM_ORDER] = Favourites.encode(drawer.customOrder)
    // The sliders' values are read once, as the start of the presets, and then dropped.
    remove(LEGACY_DRAWER_ICON_SCALE)
    remove(LEGACY_DRAWER_BLUR)
    remove(LEGACY_DRAWER_ICON_SPACING)
}

private fun Preferences.readSearch() = SearchSettings(
    searchApps = this[SEARCH_APPS] ?: defaults.search.searchApps,
    searchContacts = this[SEARCH_CONTACTS] ?: defaults.search.searchContacts,
    searchWeb = this[SEARCH_WEB] ?: defaults.search.searchWeb,
    webSearchEngine = enumOr(this[WEB_ENGINE], defaults.search.webSearchEngine),
    showHiddenApps = this[SHOW_HIDDEN] ?: defaults.search.showHiddenApps,
)

private fun MutablePreferences.writeSearch(search: SearchSettings) {
    this[SEARCH_APPS] = search.searchApps
    this[SEARCH_CONTACTS] = search.searchContacts
    this[SEARCH_WEB] = search.searchWeb
    this[WEB_ENGINE] = search.webSearchEngine.name
    this[SHOW_HIDDEN] = search.showHiddenApps
}

private fun Preferences.readGestures() = GestureSettings(
    swipeUp = GestureBinding.decode(this[SWIPE_UP], GestureBinding(GestureAction.OpenAppList)),
    swipeDown = GestureBinding.decode(this[SWIPE_DOWN], GestureBinding()),
    edgeSwipeLeft = GestureBinding.decode(this[EDGE_SWIPE_LEFT], GestureBinding()),
    edgeSwipeRight = GestureBinding.decode(this[EDGE_SWIPE_RIGHT], GestureBinding()),
    edgeDoubleSwipeLeft = GestureBinding.decode(this[EDGE_DOUBLE_SWIPE_LEFT], GestureBinding()),
    edgeDoubleSwipeRight = GestureBinding.decode(this[EDGE_DOUBLE_SWIPE_RIGHT], GestureBinding()),
    doubleTap = GestureBinding.decode(this[DOUBLE_TAP], GestureBinding()),
    tripleTap = GestureBinding.decode(this[TRIPLE_TAP], GestureBinding()),
    cutoutTap = GestureBinding.decode(this[CUTOUT_TAP], GestureBinding()),
    buttonDoubleTap = GestureBinding.decode(this[BUTTON_DOUBLE_TAP], GestureBinding()),
    buttonTripleTap = GestureBinding.decode(this[BUTTON_TRIPLE_TAP], GestureBinding()),
    buttonHold = GestureBinding.decode(this[BUTTON_HOLD], GestureBinding()),
    buttonSwipeVertical = GestureBinding.decode(this[BUTTON_SWIPE_VERTICAL], GestureBinding()),
    buttonSwipeHorizontal = GestureBinding.decode(this[BUTTON_SWIPE_HORIZONTAL], GestureBinding()),
    doubleTapDragUp = GestureBinding.decode(this[DOUBLE_TAP_DRAG_UP], GestureBinding()),
    doubleTapDragDown = GestureBinding.decode(this[DOUBLE_TAP_DRAG_DOWN], GestureBinding()),
    doubleTapDragLeft = GestureBinding.decode(this[DOUBLE_TAP_DRAG_LEFT], GestureBinding()),
    doubleTapDragRight = GestureBinding.decode(this[DOUBLE_TAP_DRAG_RIGHT], GestureBinding()),
    cornerTopLeft = GestureBinding.decode(this[CORNER_TOP_LEFT], GestureBinding()),
    cornerTopRight = GestureBinding.decode(this[CORNER_TOP_RIGHT], GestureBinding()),
    cornerBottomLeft = GestureBinding.decode(this[CORNER_BOTTOM_LEFT], GestureBinding()),
    cornerBottomRight = GestureBinding.decode(this[CORNER_BOTTOM_RIGHT], GestureBinding()),
)

private fun MutablePreferences.writeGestures(gestures: GestureSettings) {
    this[SWIPE_UP] = gestures.swipeUp.encode()
    this[SWIPE_DOWN] = gestures.swipeDown.encode()
    this[EDGE_SWIPE_LEFT] = gestures.edgeSwipeLeft.encode()
    this[EDGE_SWIPE_RIGHT] = gestures.edgeSwipeRight.encode()
    this[EDGE_DOUBLE_SWIPE_LEFT] = gestures.edgeDoubleSwipeLeft.encode()
    this[EDGE_DOUBLE_SWIPE_RIGHT] = gestures.edgeDoubleSwipeRight.encode()
    this[DOUBLE_TAP] = gestures.doubleTap.encode()
    this[TRIPLE_TAP] = gestures.tripleTap.encode()
    this[CUTOUT_TAP] = gestures.cutoutTap.encode()
    this[BUTTON_DOUBLE_TAP] = gestures.buttonDoubleTap.encode()
    this[BUTTON_TRIPLE_TAP] = gestures.buttonTripleTap.encode()
    this[BUTTON_HOLD] = gestures.buttonHold.encode()
    this[BUTTON_SWIPE_VERTICAL] = gestures.buttonSwipeVertical.encode()
    this[BUTTON_SWIPE_HORIZONTAL] = gestures.buttonSwipeHorizontal.encode()
    this[DOUBLE_TAP_DRAG_UP] = gestures.doubleTapDragUp.encode()
    this[DOUBLE_TAP_DRAG_DOWN] = gestures.doubleTapDragDown.encode()
    this[DOUBLE_TAP_DRAG_LEFT] = gestures.doubleTapDragLeft.encode()
    this[DOUBLE_TAP_DRAG_RIGHT] = gestures.doubleTapDragRight.encode()
    this[CORNER_TOP_LEFT] = gestures.cornerTopLeft.encode()
    this[CORNER_TOP_RIGHT] = gestures.cornerTopRight.encode()
    this[CORNER_BOTTOM_LEFT] = gestures.cornerBottomLeft.encode()
    this[CORNER_BOTTOM_RIGHT] = gestures.cornerBottomRight.encode()
}

private fun Preferences.readIsland() = IslandSettings(
    // Not cleared without the overlay grant: the service checks the grant before drawing.
    enabled = this[ISLAND_ENABLED] ?: defaults.island.enabled,
    showMedia = this[ISLAND_MEDIA] ?: defaults.island.showMedia,
    showCharging = this[ISLAND_CHARGING] ?: defaults.island.showCharging,
    showAlarms = this[ISLAND_ALARMS] ?: defaults.island.showAlarms,
    showNotifications = this[ISLAND_NOTIFICATIONS] ?: defaults.island.showNotifications,
    onLockScreen = this[ISLAND_LOCK_SCREEN] ?: defaults.island.onLockScreen,
    hideInLandscape = this[ISLAND_HIDE_LANDSCAPE] ?: defaults.island.hideInLandscape,
    // Zero means "derive it", so it is let through rather than clamped into the range.
    widthDp = clampOrAutomatic(this[ISLAND_WIDTH], IslandSettings.WIDTH_RANGE),
    heightDp = clampOrAutomatic(this[ISLAND_HEIGHT], IslandSettings.HEIGHT_RANGE),
    offsetXDp = (this[ISLAND_OFFSET_X] ?: defaults.island.offsetXDp)
        .coerceIn(IslandSettings.OFFSET_RANGE),
    offsetYDp = (this[ISLAND_OFFSET_Y] ?: defaults.island.offsetYDp)
        .coerceIn(IslandSettings.OFFSET_RANGE),
)

private fun clampOrAutomatic(stored: Int?, range: IntRange): Int = when {
    stored == null || stored == IslandSettings.AUTOMATIC -> IslandSettings.AUTOMATIC
    else -> stored.coerceIn(range)
}

private fun MutablePreferences.writeIsland(island: IslandSettings) {
    this[ISLAND_ENABLED] = island.enabled
    this[ISLAND_MEDIA] = island.showMedia
    this[ISLAND_CHARGING] = island.showCharging
    this[ISLAND_ALARMS] = island.showAlarms
    this[ISLAND_NOTIFICATIONS] = island.showNotifications
    this[ISLAND_LOCK_SCREEN] = island.onLockScreen
    // A switch that never did anything: Android restarts an accessibility service itself.
    remove(LEGACY_ISLAND_START_AT_BOOT)
    // The island has pages now; nothing queues or times out.
    remove(LEGACY_ISLAND_QUEUE)
    remove(LEGACY_ISLAND_COMPACT_SECONDS)
    this[ISLAND_HIDE_LANDSCAPE] = island.hideInLandscape
    this[ISLAND_WIDTH] = island.widthDp
    this[ISLAND_HEIGHT] = island.heightDp
    this[ISLAND_OFFSET_X] = island.offsetXDp
    this[ISLAND_OFFSET_Y] = island.offsetYDp
}

/** Falls back to [fallback] when the stored name is from a build that spelled it differently. */
private inline fun <reified T : Enum<T>> enumOr(stored: String?, fallback: T): T =
    stored?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: fallback

private val COLOR_SOURCE = stringPreferencesKey("color_source")
private val CUSTOM_ACCENT = intPreferencesKey("custom_accent")
private val WALLPAPER_STRENGTH = stringPreferencesKey("wallpaper_colour_strength")
private const val OPAQUE_ALPHA = 0xFF000000.toInt()
private val THEME_MODE = stringPreferencesKey("theme_mode")
private val THEMED_ICONS = booleanPreferencesKey("themed_icons")
private val NOTIFICATION_DOTS = booleanPreferencesKey("notification_dots")
private val ICON_STYLE = stringPreferencesKey("icon_style")
private val TINT_UNTHEMED = booleanPreferencesKey("tint_unthemed_icons")
/** No longer read or written; [migrateSettings] removes what an older build stored. */
internal val ICON_SHAPE = stringPreferencesKey("icon_shape")

/** Not `icon_shape`: that key held the pack-era shapes and is removed by migration v2. */
private val ICON_OUTLINE = stringPreferencesKey("icon_outline")
internal val ICON_PACK = stringPreferencesKey("icon_pack")
internal val HEADING_FONT = stringPreferencesKey("heading_font")
internal val BODY_FONT = stringPreferencesKey("body_font")

/** The single own font of builds before the font library; only migration v3 reads them. */
internal val LEGACY_FONT_NAME = stringPreferencesKey("font_name")
internal val LEGACY_FONT_VERSION = longPreferencesKey("font_version")

private val BLUR_WALLPAPER = booleanPreferencesKey("blur_wallpaper")
internal val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
private val HAND = stringPreferencesKey("hand")

private val CLOCK_FACE = stringPreferencesKey("clock_face")
/** The clock's own font before widget fonts per wallpaper; read once as their first default. */
internal val CLOCK_FONT = stringPreferencesKey("clock_font")
private val CLOCK_TIME_SCALE = floatPreferencesKey("clock_time_scale")
private val CLOCK_ALIGNMENT = stringPreferencesKey("clock_alignment")
private val CLOCK_HOUR_FORMAT = stringPreferencesKey("clock_hour_format")
private val CLOCK_SECONDS = booleanPreferencesKey("clock_seconds")
private val CLOCK_SHOW_DATE = booleanPreferencesKey("clock_show_date")
private val CLOCK_DATE_PRESET = stringPreferencesKey("clock_date_preset")
private val CLOCK_DATE_PATTERN = stringPreferencesKey("clock_date_pattern")
private val CLOCK_DATE_UPPERCASE = booleanPreferencesKey("clock_date_uppercase")
// Internal rather than private: `SettingsMigrations.kt` repairs this one key in place.
internal val CLOCK_ACCENT = stringPreferencesKey("clock_accent")
private val CLOCK_TAP_APP = stringPreferencesKey("clock_tap_app")


private val WALLPAPER_ENTRIES = stringSetPreferencesKey("wallpaper_entries")
private val WALLPAPER_CURRENT = stringPreferencesKey("wallpaper_current")
private val WALLPAPER_TARGET = stringPreferencesKey("wallpaper_target")
private val WALLPAPER_TRIGGER = stringPreferencesKey("wallpaper_trigger")
private val WALLPAPER_INTERVAL = stringPreferencesKey("wallpaper_interval")
private val WALLPAPER_SHUFFLE = booleanPreferencesKey("wallpaper_shuffle")
private val WALLPAPER_INCLUDE_LIVE = booleanPreferencesKey("wallpaper_include_live")
private val WALLPAPER_NEW_ON_TURN = booleanPreferencesKey("wallpaper_new_on_turn")
private val WALLPAPER_SHOWN_PORTRAIT = stringSetPreferencesKey("wallpaper_shown_portrait")
private val WALLPAPER_SHOWN_LANDSCAPE = stringSetPreferencesKey("wallpaper_shown_landscape")
private val WALLPAPER_LANDSCAPE = stringPreferencesKey("wallpaper_landscape")
private val WALLPAPER_LAST_CHANGED = longPreferencesKey("wallpaper_last_changed")
private val WALLPAPER_DEPTH = booleanPreferencesKey("wallpaper_depth_effect")
private val LEGACY_WALLPAPER_OUTLINE = booleanPreferencesKey("wallpaper_outline")
private val LEGACY_OUTLINE_STYLE = stringPreferencesKey("wallpaper_outline_style")
private val LEGACY_OUTLINE_REVEAL = stringPreferencesKey("wallpaper_outline_reveal")
private val WALLPAPER_FX_OFF = stringSetPreferencesKey("wallpaper_fx_off")
private val WALLPAPER_TRANSITION_SPEED = stringPreferencesKey("wallpaper_transition_speed")
private val WALLPAPER_TURN_SENSITIVITY = stringPreferencesKey("wallpaper_turn_sensitivity")
private val WALLPAPER_HOME_ID = intPreferencesKey("wallpaper_home_id")
private val WALLPAPER_HOME_ENTRY = stringPreferencesKey("wallpaper_home_entry")

private val DRAWER_SEARCH_FIELD = booleanPreferencesKey("drawer_search_field")
private val DRAWER_FOCUS_SEARCH = booleanPreferencesKey("drawer_focus_search_on_open")
private val DRAWER_LABELS = booleanPreferencesKey("drawer_labels")
private val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
private val DRAWER_SPACING = stringPreferencesKey("drawer_spacing")
private val DRAWER_ORDER = stringPreferencesKey("drawer_order")
private val DRAWER_CUSTOM_ORDER = stringPreferencesKey("drawer_custom_order")
private val LEGACY_DRAWER_ICON_SCALE = floatPreferencesKey("drawer_icon_scale")
private val LEGACY_DRAWER_BLUR = booleanPreferencesKey("drawer_blur")
private val LEGACY_DRAWER_ICON_SPACING = floatPreferencesKey("drawer_icon_spacing")

private val SEARCH_APPS = booleanPreferencesKey("search_apps")
private val SEARCH_CONTACTS = booleanPreferencesKey("search_contacts")
private val SEARCH_WEB = booleanPreferencesKey("search_web")
private val WEB_ENGINE = stringPreferencesKey("web_engine")
private val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")

private val SWIPE_UP = stringPreferencesKey("gesture_swipe_up")
private val SWIPE_DOWN = stringPreferencesKey("gesture_swipe_down")
private val EDGE_SWIPE_LEFT = stringPreferencesKey("gesture_edge_swipe_left")
private val EDGE_SWIPE_RIGHT = stringPreferencesKey("gesture_edge_swipe_right")
private val EDGE_DOUBLE_SWIPE_LEFT = stringPreferencesKey("gesture_edge_double_swipe_left")
private val EDGE_DOUBLE_SWIPE_RIGHT = stringPreferencesKey("gesture_edge_double_swipe_right")
private val DOUBLE_TAP = stringPreferencesKey("gesture_double_tap")
private val TRIPLE_TAP = stringPreferencesKey("gesture_triple_tap")
private val CUTOUT_TAP = stringPreferencesKey("gesture_cutout_tap")
private val DOUBLE_TAP_DRAG_UP = stringPreferencesKey("gesture_double_tap_drag_up")
private val DOUBLE_TAP_DRAG_DOWN = stringPreferencesKey("gesture_double_tap_drag_down")
private val DOUBLE_TAP_DRAG_LEFT = stringPreferencesKey("gesture_double_tap_drag_left")
private val DOUBLE_TAP_DRAG_RIGHT = stringPreferencesKey("gesture_double_tap_drag_right")
private val CORNER_TOP_LEFT = stringPreferencesKey("gesture_corner_top_left")
private val CORNER_TOP_RIGHT = stringPreferencesKey("gesture_corner_top_right")
private val CORNER_BOTTOM_LEFT = stringPreferencesKey("gesture_corner_bottom_left")
private val CORNER_BOTTOM_RIGHT = stringPreferencesKey("gesture_corner_bottom_right")
private val BUTTON_DOUBLE_TAP = stringPreferencesKey("gesture_button_double_tap")
private val BUTTON_TRIPLE_TAP = stringPreferencesKey("gesture_button_triple_tap")
private val BUTTON_HOLD = stringPreferencesKey("gesture_button_hold")
private val BUTTON_SWIPE_VERTICAL = stringPreferencesKey("gesture_button_swipe_vertical")
private val BUTTON_SWIPE_HORIZONTAL = stringPreferencesKey("gesture_button_swipe_horizontal")

private val ISLAND_ENABLED = booleanPreferencesKey("island_enabled")
private val ISLAND_MEDIA = booleanPreferencesKey("island_media")
private val ISLAND_CHARGING = booleanPreferencesKey("island_charging")
private val ISLAND_ALARMS = booleanPreferencesKey("island_alarms")
private val ISLAND_NOTIFICATIONS = booleanPreferencesKey("island_notifications")
private val ISLAND_LOCK_SCREEN = booleanPreferencesKey("island_lock_screen")
private val LEGACY_ISLAND_QUEUE = booleanPreferencesKey("island_queue")
private val LEGACY_ISLAND_START_AT_BOOT = booleanPreferencesKey("island_start_at_boot")
private val ISLAND_HIDE_LANDSCAPE = booleanPreferencesKey("island_hide_landscape")
private val LEGACY_ISLAND_COMPACT_SECONDS = intPreferencesKey("island_compact_seconds")
private val ISLAND_WIDTH = intPreferencesKey("island_width_dp")
private val ISLAND_HEIGHT = intPreferencesKey("island_height_dp")
private val ISLAND_OFFSET_X = intPreferencesKey("island_offset_x_dp")
private val ISLAND_OFFSET_Y = intPreferencesKey("island_offset_y_dp")
