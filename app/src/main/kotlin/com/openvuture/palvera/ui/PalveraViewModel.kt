package com.openvuture.palvera.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureBinding
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import com.openvuture.palvera.launcher.phone.PhoneControlProblem
import com.openvuture.palvera.launcher.phone.PhoneSlider
import com.openvuture.palvera.BuildConfig
import com.openvuture.palvera.R
import com.openvuture.palvera.data.Favourites
import com.openvuture.palvera.data.FirstStartStore
import com.openvuture.palvera.data.UpdateCheckStore
import com.openvuture.palvera.launcher.update.NoUpdatePackage
import com.openvuture.palvera.launcher.update.UpdateInstallReceiver
import com.openvuture.palvera.launcher.update.UpdateInstaller
import com.openvuture.palvera.data.Settings
import com.openvuture.palvera.data.WidgetKind
import com.openvuture.palvera.launcher.AppCustomizations
import com.openvuture.palvera.launcher.AppRepository
import com.openvuture.palvera.launcher.ContactSource
import com.openvuture.palvera.launcher.IconSource
import com.openvuture.palvera.launcher.InstalledApp
import com.openvuture.palvera.launcher.LauncherWidgetHost
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.launcher.SearchResults
import com.openvuture.palvera.launcher.WallpaperColorSource
import com.openvuture.palvera.launcher.WebSearch
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.LayoutBook
import com.openvuture.palvera.launcher.home.ScreenForm
import com.openvuture.palvera.launcher.island.IslandAccessibilityService
import com.openvuture.palvera.palvera
import com.openvuture.palvera.ui.onboarding.FirstStartController
import com.openvuture.palvera.ui.theme.wallpaperBrightnessOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Holds what screens read and owns every write, so no Context-backed query reaches composition. */
@OptIn(FlowPreview::class)
class PalveraViewModel(application: Application) : AndroidViewModel(application) {

    private val apps = AppRepository(application)

    /** Shared with the island service, so it lives on the application: the island outlives HomeActivity. */
    private val container = application.palvera
    private val store = container.store

    private val wallpaperColors = WallpaperColorSource(application)
    private val contacts = ContactSource(application)
    private val widgetHost = LauncherWidgetHost(application)

    val icons = IconController(
        context = application,
        apps = apps,
        scope = viewModelScope,
        snapshot = { uiState.value },
        appFor = ::appFor,
        updateSettings = { change -> updateSettings(change) },
        report = { _message.value = it },
    )

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _editing = MutableStateFlow(false)
    val editing: StateFlow<Boolean> = _editing.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val wallpaper = WallpaperController(
        context = application,
        store = store,
        scope = viewModelScope,
        report = { _message.value = it },
        onRemoved = { home.forgetWallpaper(it) },
    )

    val menuGlyph = MenuGlyphController(
        context = application,
        store = store,
        scope = viewModelScope,
        report = { _message.value = it },
    )

    val fonts = FontController(
        context = application,
        scope = viewModelScope,
        updateSettings = { change -> updateSettings(change) },
        forgetFont = store::forgetUploadedFont,
        report = { _message.value = it },
    )

    val firstStart = FirstStartController(FirstStartStore(application), BuildConfig.VERSION_CODE)

    val update = UpdateController(
        store = UpdateCheckStore(application),
        scope = viewModelScope,
        installedVersion = BuildConfig.VERSION_NAME,
        updatePackage = if (BuildConfig.HAS_UPDATE_CHECK) UpdateInstaller(application) else NoUpdatePackage,
        installOutcomes = if (BuildConfig.HAS_UPDATE_CHECK) UpdateInstallReceiver.installOutcomes else emptyFlow(),
    )

    val transfer = SettingsTransferController(
        context = application,
        store = store,
        scope = viewModelScope,
        report = { _message.value = it },
        releaseWidgets = { ids -> ids.forEach(widgetHost::release) },
        withLibrariesLocked = { block -> wallpaper.whileLibraryLocked { fonts.whileLibraryLocked { block() } } },
    )

    val info = InfoWidgetController(
        context = application,
        store = store,
        scope = viewModelScope,
        placedWidgets = store.layoutBook.map { it.nativeWidgets() },
        report = { _message.value = it },
    )

    fun report(message: String) {
        _message.value = message
    }

    /** The same, from a string resource; resolved now, in the application's current language. */
    fun report(@StringRes message: Int, vararg args: Any) {
        _message.value = text(message, *args)
    }

    private fun text(@StringRes id: Int, vararg args: Any): String = getApplication<Application>().getString(id, *args)

    val depth = DepthController(context = application, store = store, scope = viewModelScope)

    val wallOwner = WallOwner(context = application, store = store, scope = viewModelScope)

    private val home = HomeLayoutController(
        store = store,
        scope = viewModelScope,
        widgetHost = widgetHost,
        density = { application.resources.displayMetrics.density },
        report = { _message.value = text(it) },
    )

    val widgets = WidgetController(widgetHost = widgetHost, home = home)

    init {
        // Switching the picture switches the layout; a picture without one gets a copy first.
        viewModelScope.launch { wallOwner.owner.collect(home::onOwnerChanged) }
    }

    private val _overlay = MutableStateFlow<Overlay>(Overlay.None)

    /** Kept here, not in the activity: a wallpaper change relaunches it and nothing is saved across. */
    val overlay: StateFlow<Overlay> = _overlay.asStateFlow()

    fun showOverlay(overlay: Overlay) { _overlay.value = overlay }

    private val installedApps: StateFlow<List<InstalledApp>> = apps.observeApps()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Everything that comes out of the store, folded first so `combine` stays readable. */
    private data class Stored(
        val layouts: LayoutBook,
        val customizations: AppCustomizations,
        val settings: Settings,
    )

    private val stored = combine(
        store.layoutBook,
        store.customizations,
        store.settings,
        ::Stored,
    )

    val uiState: StateFlow<PalveraUiState> = combine(
        installedApps,
        stored,
        wallpaperColors.observeTones(),
        home.screenForm,
        wallOwner.owner,
    ) { apps, stored, tones, screenForm, owner ->
        val byName = visibleApps(apps, stored.customizations, stored.settings.search)
        PalveraUiState(
            // Loading only until the first app list; the other flows have correct defaults.
            loading = apps.isEmpty(),
            apps = apps,
            visibleApps = byName,
            drawerApps = inDrawerOrder(byName, stored.settings.drawer.order, stored.settings.drawer.customOrder) {
                stored.customizations.labelFor(it.app)
            },
            layouts = home.visible(stored.layouts, owner),
            screenForm = screenForm,
            customizations = stored.customizations,
            settings = stored.settings,
            wallpaperBrightness = wallpaperBrightnessOf(tones.primary),
            wallpaperTones = tones,
        )
    }
        // Off main: ranks and sorts every app and queries the widget host on every settings change.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, PalveraUiState())

    /** Debounced, because the contact query per keystroke is what makes search feel heavy. */
    val searchResults: StateFlow<SearchResults> = combine(
        _query.debounce(SEARCH_DEBOUNCE_MS),
        uiState,
    ) { query, state -> query to state }
        .map { (query, state) -> SearchResults(query.trim(), rankSearch(query, state) { contacts.search(it) }) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SearchResults())

    fun launchByKey(componentKey: String) {
        val app = appFor(componentKey)
        if (app == null) {
            _message.value = text(R.string.home_app_not_installed)
            return
        }
        launch(app)
    }

    fun onQueryChange(text: String) { _query.value = text }

    fun clearQuery() { _query.value = "" }

    fun setEditing(value: Boolean) {
        _editing.value = value
        if (!value) lastEdited = null
    }

    fun consumeMessage() { _message.value = null }

    fun appFor(componentKey: String): InstalledApp? =
        uiState.value.apps.firstOrNull { it.componentKey == componentKey }

    fun launch(app: InstalledApp) {
        if (!apps.launch(app, sourceBounds = null)) {
            _message.value = text(R.string.home_cannot_open_app, uiState.value.customizations.labelFor(app))
        }
    }

    fun openAppInfo(app: InstalledApp) {
        if (!apps.openAppInfo(app, sourceBounds = null)) {
            _message.value = text(R.string.home_cannot_open_app_info)
        }
    }

    fun open(result: SearchResult) {
        when (result) {
            is SearchResult.App -> launch(result.app)
            is SearchResult.Contact -> startIntent(contacts.open(result), "contact", R.string.search_cannot_open_contact)
            is SearchResult.WebSearch -> startIntent(
                WebSearch.intentFor(
                    result.query,
                    uiState.value.settings.search.webSearchEngine,
                    WebSearch.hasSystemSearch(getApplication<Application>().packageManager),
                ),
                "web search",
                R.string.search_cannot_open_web_search,
            )
        }
        clearQuery()
    }

    fun uninstall(app: InstalledApp) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startIntent(intent, "the uninstaller", R.string.home_cannot_open_uninstaller)
    }

    /** [what] names the target in the log; [failure] is what the user is told. */
    private fun startIntent(intent: Intent, what: String, @StringRes failure: Int) {
        try {
            getApplication<Application>().startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "no activity handles $what", e)
            _message.value = text(failure)
        }
    }

    fun onScreenMeasured(form: ScreenForm, raster: BoardRaster, corner: ReservedCorner?) = home.onScreenMeasured(form, raster, corner)

    fun dropItem(form: ScreenForm, item: HomeItem, column: Int, row: Int) = home.dropItem(form, item, column, row)

    /** The widget last opened in the editor, until edit mode ends; see `WidgetActions.lastEdited`. */
    var lastEdited: WidgetKind? = null
        private set

    fun openEditor(kind: WidgetKind) {
        lastEdited = kind
        showOverlay(Overlay.WidgetEditor(kind))
    }

    /** Whether the user has granted notification access, re-read whenever they come back. */
    val mediaAccess: StateFlow<Boolean> = container.mediaAccess

    /** Said out loud rather than swallowed: the button did nothing and the user saw it. */
    fun reportMissingNotificationSettings() {
        _message.value = text(R.string.island_no_notification_access_screen)
    }

    /** True when the accessibility list should open, so the action works next time. */
    fun runPhoneAction(binding: GestureBinding): Boolean {
        val problem = container.phone.perform(binding) ?: return false
        _message.value = text(
            when (problem) {
                PhoneControlProblem.NoTorch -> R.string.phone_no_torch
                PhoneControlProblem.NoClockApp -> R.string.phone_no_clock_app
                PhoneControlProblem.NeedsAccessibility -> R.string.phone_lock_needs_service
                PhoneControlProblem.RingerBlocked -> R.string.phone_ringer_blocked
            },
        )
        return problem == PhoneControlProblem.NeedsAccessibility
    }

    fun beginPhoneSlider(action: GestureAction): PhoneSlider? = container.phone.beginSlider(action)

    /** The camera double tap's binding as stored, not as the screen last saw it. */
    suspend fun storedCameraGesture(): GestureBinding = store.settings.first().gestures.cutoutTap

    fun preparePhoneControls() {
        container.phone
    }

    /** Same again for the screen the island's own service is switched on from. */
    fun reportMissingAccessibilitySettings() {
        _message.value = text(R.string.island_no_accessibility_screen)
    }

    fun refreshMediaAccess() = container.refreshMediaAccess()

    fun rename(componentKey: String, newLabel: String?) {
        val trimmed = newLabel?.trim()?.ifEmpty { null }
        updateCustomizations(componentKey) { it.copy(customLabel = trimmed) }
        _message.value = if (trimmed == null) text(R.string.home_name_reset) else text(R.string.home_renamed_to, trimmed)
    }

    /** Sets, or with null clears, where one app's icon comes from. */
    fun setIconSource(componentKey: String, source: IconSource?) {
        updateCustomizations(componentKey) { it.copy(borrowedIconFrom = source?.encode()) }
        icons.clearCache()
        _message.value = text(if (source == null) R.string.home_icon_reset else R.string.home_icon_changed)
    }

    fun setTags(componentKey: String, tags: Set<String>) {
        updateCustomizations(componentKey) { it.copy(tags = tags.map { tag -> tag.trim() }.filter { tag -> tag.isNotEmpty() }.toSet()) }
        _message.value = text(if (tags.isEmpty()) R.string.home_tags_cleared else R.string.home_tags_saved)
    }

    fun setHidden(componentKey: String, hidden: Boolean) {
        updateCustomizations(componentKey) { it.copy(hidden = hidden) }
        _message.value = text(if (hidden) R.string.home_hidden_from_app_list else R.string.home_visible_again)
    }

    private fun updateCustomizations(
        componentKey: String,
        change: (com.openvuture.palvera.launcher.AppCustomization) -> com.openvuture.palvera.launcher.AppCustomization,
    ) {
        // Against the store, not the snapshot: early defaults would erase other apps' customisations.
        viewModelScope.launch {
            store.updateCustomizations { it.with(componentKey, change) }
        }
    }

    /** Applies [change] to the stored settings: uiState holds defaults until the first emission. */
    fun updateSettings(change: (Settings) -> Settings) {
        // Appearance changes invalidate rendered icons, or the grid keeps the old shape.
        icons.clearCache()
        viewModelScope.launch { store.updateSettings(change) }
    }

    fun hasContactPermission(): Boolean = contacts.hasPermission()

    fun pinToMenu(componentKey: String) = updateFavourites(R.string.menu_added) { Favourites.pin(it, componentKey) }

    fun unpinFromMenu(componentKey: String) =
        updateFavourites(R.string.menu_removed) { Favourites.unpin(it, componentKey) }

    /** Not through [updateSettings]: pinning an app changes no icon, so the cache stays. */
    private fun updateFavourites(@StringRes report: Int?, change: (List<String>) -> List<String>) {
        viewModelScope.launch {
            val written = store.updateSettings { it.copy(menu = it.menu.copy(favourites = change(it.menu.favourites))) }
            if (written && report != null) _message.value = text(report)
        }
    }

    private val _islandServiceEnabled =
        MutableStateFlow(IslandAccessibilityService.isEnabled(application))

    /** Whether the island's accessibility service is on; a flow because the grant happens elsewhere. */
    val islandServiceEnabled: StateFlow<Boolean> = _islandServiceEnabled.asStateFlow()

    fun refreshIslandPermissions() {
        _islandServiceEnabled.value = IslandAccessibilityService.isEnabled(getApplication())
        refreshMediaAccess()
    }

    /** Only writes the setting; the system-bound accessibility service watches it itself. */
    fun setIslandEnabled(enabled: Boolean) {
        updateSettings { it.copy(island = it.island.copy(enabled = enabled)) }
    }

    // No onCleared teardown: the media source is the application's and the island still needs it.

    private companion object {
        const val TAG = "PalveraViewModel"
        const val STOP_TIMEOUT_MS = 5_000L

        /** Long enough to skip the letters between two keystrokes, short enough to feel live. */
        const val SEARCH_DEBOUNCE_MS = 120L
    }
}
