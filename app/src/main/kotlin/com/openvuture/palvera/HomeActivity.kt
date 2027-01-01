package com.openvuture.palvera

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.Build
import android.view.MotionEvent
import android.view.inspector.WindowInspector
import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.openvuture.palvera.BuildConfig
import com.openvuture.palvera.launcher.live.TransitionPreviewPlayer
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.data.Hand
import com.openvuture.palvera.data.MenuFunction
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.launcher.notifiedPackages
import com.openvuture.palvera.launcher.live.TurnAngle
import com.openvuture.palvera.launcher.island.HomePresence
import com.openvuture.palvera.ui.DepthState
import com.openvuture.palvera.ui.Overlay
import com.openvuture.palvera.ui.AppOverlays
import com.openvuture.palvera.ui.PalveraActions
import com.openvuture.palvera.ui.PalveraRoot
import com.openvuture.palvera.ui.PalveraViewModel
import com.openvuture.palvera.ui.WidgetActions
import com.openvuture.palvera.ui.components.DepthBackground
import com.openvuture.palvera.ui.components.LocalFeedback
import com.openvuture.palvera.ui.components.LocalNotifiedPackages
import com.openvuture.palvera.ui.components.LocalFrostSource
import com.openvuture.palvera.ui.components.LocalIconLoader
import com.openvuture.palvera.ui.components.LocalOverlayTurnAlpha
import com.openvuture.palvera.ui.components.LocalWidgetViewHost
import com.openvuture.palvera.ui.components.TurnBackdrop
import com.openvuture.palvera.ui.components.WallpaperBlur
import com.openvuture.palvera.ui.components.isWallpaperBlurAvailable
import com.openvuture.palvera.ui.components.rememberFeedback
import com.openvuture.palvera.ui.components.rememberHomeFrost
import com.openvuture.palvera.ui.components.rememberIconLoader
import com.openvuture.palvera.ui.components.rememberOverlayTurnAlpha
import com.openvuture.palvera.ui.drawer.drawerColumnChoices
import com.openvuture.palvera.ui.drawer.drawerPitchFor
import com.openvuture.palvera.ui.drawer.AppDrawer
import com.openvuture.palvera.ui.drawer.AppDrawerActions
import com.openvuture.palvera.ui.drawer.AppDrawerContent
import com.openvuture.palvera.ui.drawer.rememberAppDrawerState
import com.openvuture.palvera.ui.home.HomeAction
import com.openvuture.palvera.ui.home.StatusBarSwipeWatch
import com.openvuture.palvera.ui.home.HomeGesture
import com.openvuture.palvera.ui.home.HomeGestureEvent
import com.openvuture.palvera.ui.home.LocalSwipeFeedback
import com.openvuture.palvera.ui.home.WidgetEditorOverlay
import com.openvuture.palvera.ui.home.rememberHomeGestureHandler
import com.openvuture.palvera.ui.home.rememberSwipeFeedbackState
import com.openvuture.palvera.ui.menu.CornerMenuActions
import com.openvuture.palvera.ui.menu.rememberCornerMenuState
import com.openvuture.palvera.ui.menu.toImageVectorOrNull
import com.openvuture.palvera.ui.search.SearchOverlay
import com.openvuture.palvera.ui.settings.AboutSetup
import com.openvuture.palvera.ui.settings.IconSetup
import com.openvuture.palvera.ui.settings.IslandSetup
import com.openvuture.palvera.ui.settings.LucideAccess
import com.openvuture.palvera.ui.settings.SettingsContext
import com.openvuture.palvera.ui.settings.SettingsScreen
import com.openvuture.palvera.ui.settings.WallpaperActions
import com.openvuture.palvera.ui.theme.Motion
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.PalveraTheme
import com.openvuture.palvera.ui.theme.iconColors
import com.openvuture.palvera.ui.wallpaper.DeckActions
import com.openvuture.palvera.ui.wallpaper.WallpaperDeck
import com.openvuture.palvera.ui.wallpaper.WallpaperSortDialog
import com.openvuture.palvera.ui.widgets.LocalInfoFeeds
import com.openvuture.palvera.ui.widgets.LocalInfoWidgetActions
import com.openvuture.palvera.ui.widgets.LocalWidgetAction
import com.openvuture.palvera.ui.home.perform
import com.openvuture.palvera.ui.onboarding.FirstStartLayer
import com.openvuture.palvera.ui.onboarding.FirstStartScreen
import com.openvuture.palvera.ui.onboarding.UpdateAvailableNote
import com.openvuture.palvera.ui.UpdateStep
import com.openvuture.palvera.launcher.update.UpdateInstallReceiver
import com.openvuture.palvera.ui.onboarding.TourScene
import com.openvuture.palvera.ui.widgets.LocalWidgetSettings
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Draws edge to edge because a launcher owns the whole screen. */
class HomeActivity : ComponentActivity() {

    private val viewModel: PalveraViewModel by viewModels()

    private val statusBarSwipe by lazy {
        StatusBarSwipeWatch(ViewConfiguration.get(this).scaledTouchSlop.toFloat(), HomePresence::onStatusBarShown)
    }

    // A menu or dialog of home's own takes the focus too; only a window from elsewhere counts as covering.
    private val focusCheck = Runnable { HomePresence.onHomeFocus(this, ownWindowHasFocus()) }

    /** Home gesture arrives as a new intent (singleTask); it closes whatever is open. */
    private val homeRequested = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** A double tap on the island at the camera, handed over by the island service to run the camera gesture. */
    // A channel, not a shared flow: on a cold start the request arrives before anything collects it.
    private val cameraDoubleTapped = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)

    private val firstStartLaunchers = FirstStartLaunchers(this) { viewModel }

    private val infoLaunchers = InfoWidgetLaunchers(this, { viewModel.info }, { viewModel.report(it) })

    private val pickers = PickerLaunchers(this) { viewModel }

    private val widgetBinding = WidgetBindingFlow(this) { viewModel }

    private val orientationFollower = OrientationFollower(this) { viewModel }

    private val externalScreens = ExternalScreens(this) { viewModel }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pickers.saveState(outState)
    }

    /** The screen turned: the other orientation's wallpaper goes up. Declared in configChanges, so no restart. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        orientationFollower.onConfigurationChanged(newConfig)
    }

    /** Kills the process so the store migrates imported settings on the next open. */
    private fun restartWithImportedSettings() {
        startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        Runtime.getRuntime().exit(0)
    }

    /** Removed once read, so a recreated activity does not run the gesture a second time. */
    private fun takeCameraDoubleTap(intent: Intent?): Boolean {
        if (intent?.getBooleanExtra(EXTRA_CAMERA_DOUBLE_TAP, false) != true) return false
        intent.removeExtra(EXTRA_CAMERA_DOUBLE_TAP)
        cameraDoubleTapped.trySend(Unit)
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (externalScreens.openIslandSettingsIfAsked(intent)) return
        if (externalScreens.openSettingsFromAppList(intent)) return
        if (takeCameraDoubleTap(intent)) return
        homeRequested.tryEmit(Unit)
    }

    // A listening host keeps every provider alive, so it listens only while home is on screen.
    override fun onStart() {
        super.onStart()
        // Started, not resumed: a translucent system screen or a picture-in-picture window only pauses home.
        HomePresence.onHomeShown(this)
        viewModel.widgets.startWidgets()
        // Also catches up a slideshow timer that ran out while the launcher was not running.
        viewModel.wallpaper.onHomeVisible()
        // Palvera's live wallpaper is turned on and off in the system's picker, so it is re-read here.
        viewModel.wallpaper.refreshLiveActive()
        firstStartLaunchers.onLauncherStarted()
        // Not before the first start is through: nothing goes out before the user has seen Palvera.
        if (viewModel.firstStart.isDecided.value && viewModel.firstStart.screen.value == FirstStartScreen.None) {
            viewModel.update.onHomeVisible()
        }
        viewModel.wallpaper.onOrientationChanged()
        viewModel.depth.onHomeVisible()
        viewModel.info.onHomeVisible()
        viewModel.wallOwner.onHomeVisible()
    }

    // Grants are made on system screens, and over a translucent home those only pause it: onStart would miss them.
    override fun onResume() {
        super.onResume()
        HomePresence.onHomeResumed(this)
        viewModel.refreshMediaAccess()
        viewModel.refreshIslandPermissions()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        window.decorView.removeCallbacks(focusCheck)
        if (hasFocus) {
            HomePresence.onHomeFocus(this, true)
        } else {
            // The new window gets its focus a moment after home loses it.
            window.decorView.postDelayed(focusCheck, FOCUS_SETTLE_MS)
        }
    }

    private fun ownWindowHasFocus(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return WindowInspector.getGlobalWindowViews().any { it.hasWindowFocus() }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        statusBarSwipe.onTouch(event) {
            val insets = window.decorView.rootWindowInsets?.let(WindowInsetsCompat::toWindowInsetsCompat)
            val statusBarTop = insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())?.top ?: 0
            maxOf(statusBarTop.toFloat(), STATUS_BAR_EDGE_MIN_DP * resources.displayMetrics.density)
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onPause() {
        super.onPause()
        window.decorView.removeCallbacks(focusCheck)
        HomePresence.onHomePaused(this)
    }

    override fun onStop() {
        super.onStop()
        statusBarSwipe.release()
        HomePresence.onHomeHidden(this)
        viewModel.widgets.stopWidgets()
        viewModel.info.onHomeHidden()
        TurnAngle.forgetKeptUpright()
    }

    /** Window-scoped only; transient-by-swipe so a top swipe can still bring the bar back. */
    private fun applyStatusBarVisibility(hidden: Boolean) {
        statusBarSwipe.onBarHidden(hidden)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        if (hidden) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun hideKeyboard() {
        WindowInsetsControllerCompat(window, window.decorView)
            .hide(WindowInsetsCompat.Type.ime())
    }

    // The configure flow predates result APIs: only the system may open a provider's setup screen.
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        widgetBinding.onActivityResult(requestCode, resultCode)
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pickers.restoreState(savedInstanceState)

        // The island notification is tapped when the launcher is not running, so cold starts land here.
        externalScreens.openIslandSettingsIfAsked(intent)
        // A restored activity gets its first intent again; the double tap it carried has already run.
        if (savedInstanceState == null) takeCameraDoubleTap(intent)

        orientationFollower.start()
        // Early, so the torch callback has reported the real state before the first toggle.
        viewModel.preparePhoneControls()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val editing by viewModel.editing.collectAsStateWithLifecycle()
            val depth by viewModel.depth.state.collectAsStateWithLifecycle()
            val depthOnScreen by viewModel.depth.onScreen.collectAsStateWithLifecycle()
            val transferRunning by viewModel.transfer.running.collectAsStateWithLifecycle()
            val isUpdateCheckOn by viewModel.update.isEnabled.collectAsStateWithLifecycle()
            val newestVersion by viewModel.update.newest.collectAsStateWithLifecycle()
            val query by viewModel.query.collectAsStateWithLifecycle()
            val results by viewModel.searchResults.collectAsStateWithLifecycle()
            val message by viewModel.message.collectAsStateWithLifecycle()
            val mediaAccess by viewModel.mediaAccess.collectAsStateWithLifecycle()
            val islandServiceEnabled by viewModel.islandServiceEnabled.collectAsStateWithLifecycle()
            val liveActive by viewModel.wallpaper.liveActive.collectAsStateWithLifecycle()
            val sorting by viewModel.wallpaper.sorting.collectAsStateWithLifecycle()
            val transitionPreview = remember { TransitionPreviewPlayer(applicationContext) { viewModel.uiState.value.settings.wallpaper } }

            // A window call, not layout: per-frame calls would fight the transient-swipe behaviour.
            LaunchedEffect(state.settings.homeScreen.hideStatusBar) {
                applyStatusBarVisibility(state.settings.homeScreen.hideStatusBar)
            }

            val uploadedFonts by viewModel.fonts.fonts.collectAsStateWithLifecycle()

            PalveraTheme(
                themeMode = state.settings.appearance.theme,
                colorSource = state.settings.appearance.colorSource,
                customAccent = state.settings.appearance.customAccent,
                wallpaperStrength = state.settings.appearance.wallpaperStrength,
                wallpaperBrightness = state.wallpaperBrightness,
                wallpaperTones = state.wallpaperTones,
                headingFont = state.settings.appearance.headingFont,
                bodyFont = state.settings.appearance.bodyFont,
                uploadedFonts = uploadedFonts,
            ) {
                val snackbarHost = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val feedback = rememberFeedback { text ->
                    scope.launch {
                        // An offer to undo is not swept away by a passing message; it waits.
                        val current = snackbarHost.currentSnackbarData
                        if (current?.visuals?.actionLabel == null) current?.dismiss()
                        snackbarHost.showSnackbar(text, duration = SnackbarDuration.Short)
                    }
                }

                // Held by the view model so a relaunch (setting a wallpaper) keeps the undo offer.
                val pendingUndo by viewModel.widgets.pendingUndo.collectAsStateWithLifecycle()
                LaunchedEffect(pendingUndo) {
                    val removed = pendingUndo ?: return@LaunchedEffect
                    val answer = snackbarHost.showSnackbar(
                        message = getString(R.string.home_widget_removed, getString(removed.labelRes)),
                        actionLabel = getString(R.string.common_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (answer == SnackbarResult.ActionPerformed) viewModel.widgets.undoRemoval() else viewModel.widgets.settleUndo()
                }

                // Key the icon cache; derived in ui/theme so the contrast guard sees every colour.
                val icons = Palvera.icons
                val iconStyleChoice = state.settings.appearance.iconStyle
                val iconColors = remember(icons, iconStyleChoice) { icons.iconColors(iconStyleChoice) }
                // Composed icons keep their bitmap until a key changes, so customisations must be a key.
                val appearanceKey = remember(state.settings.appearance, iconColors, state.customizations) {
                    Triple(state.settings.appearance, iconColors, state.customizations)
                }

                // The icon picker previews packs with the same colours the grid renders with.
                LaunchedEffect(iconColors, icons) {
                    viewModel.icons.currentIconColors = iconColors
                    viewModel.icons.currentIconPalette = icons
                }
                val iconLoader = rememberIconLoader(viewModel.icons, iconColors)

                LaunchedEffect(message) {
                    message?.let {
                        feedback.confirm(it)
                        viewModel.consumeMessage()
                    }
                }

                val swipeGlow = rememberSwipeFeedbackState()
                val homeFrost = rememberHomeFrost(
                    entry = state.settings.wallpaper.onHome,
                    depthBackground = (depth as? DepthState.Ready)?.background,
                    load = viewModel.wallpaper::thumbnail,
                )

                val infoFeeds by viewModel.info.feeds.collectAsStateWithLifecycle()
                val timer = state.settings.widgets.info.timer
                val infoActions = remember(timer) {
                    infoLaunchers.actions(
                        timerRunning = { timer.endsAt?.let { it > System.currentTimeMillis() } == true },
                        timerEnded = { timer.endsAt?.let { it <= System.currentTimeMillis() } == true },
                    )
                }

                // Collected only while wanted and allowed: collecting is what makes the listener read the shade.
                val dotsWanted = state.settings.appearance.notificationDots && mediaAccess
                val notified by remember(dotsWanted) { if (dotsWanted) notifiedPackages() else flowOf(emptySet()) }
                    .collectAsStateWithLifecycle(emptySet())

                CompositionLocalProvider(
                    LocalNotifiedPackages provides notified,
                    LocalFeedback provides feedback,
                    LocalIconLoader provides iconLoader,
                    LocalWidgetViewHost provides viewModel.widgets.widgetViewHost,
                    LocalWidgetSettings provides state.settings.widgets,
                    LocalSwipeFeedback provides swipeGlow,
                    LocalInfoFeeds provides infoFeeds,
                    LocalInfoWidgetActions provides infoActions,
                    LocalFrostSource provides homeFrost,
                    LocalOverlayTurnAlpha provides rememberOverlayTurnAlpha(),
                ) {
                    val drawer = rememberAppDrawerState()

                    // The platform blurs behind a window, so home, corner menu and settings share one blur.
                    val cornerMenu = rememberCornerMenuState()
                    val ownGlyph by viewModel.menuGlyph.glyph.collectAsStateWithLifecycle()
                    LaunchedEffect(ownGlyph) { cornerMenu.ownGlyph = ownGlyph?.toImageVectorOrNull() }
                    val lucideGlyph by viewModel.menuGlyph.lucideVector.collectAsStateWithLifecycle()
                    LaunchedEffect(lucideGlyph) { cornerMenu.lucideGlyph = lucideGlyph }
                    val blurForHome = state.settings.homeScreen.blurWallpaper
                    // Not `remember`: setting a wallpaper relaunches the activity and stateNotNeeded drops saved state.
                    val overlay by viewModel.overlay.collectAsStateWithLifecycle()
                    // Settings and the widget editor stand on the blurred wallpaper.
                    val settingsOpen = overlay is Overlay.Settings || overlay is Overlay.WidgetEditor
                    val settingsIn = remember { Animatable(0f) }
                    LaunchedEffect(settingsOpen) {
                        if (settingsOpen) settingsIn.animateTo(1f, Motion.entering()) else settingsIn.snapTo(0f)
                    }
                    // With the depth effect drawing the wallpaper, nothing behind the window shows.
                    val windowBlur = {
                        maxOf(
                            if (blurForHome) 1f else 0f,
                            cornerMenu.progress,
                            settingsIn.value,
                        )
                    }
                    WallpaperBlur(
                        enabled = depthOnScreen !is DepthState.Ready &&
                            (blurForHome || cornerMenu.isVisible || settingsOpen),
                        progress = windowBlur,
                    )

                    LaunchedEffect(Unit) {
                        homeRequested.collect {
                            cornerMenu.onHomePressed()
                            drawer.close()
                            viewModel.showOverlay(Overlay.None)
                            viewModel.setEditing(false)
                        }
                    }

                    // Hide the keyboard at window level, or it returns with the window after an app launch.
                    LaunchedEffect(overlay) {
                        if (overlay is Overlay.None && !drawer.isVisible) hideKeyboard()
                    }
                    val lifecycleOwner = LocalLifecycleOwner.current
                    LaunchedEffect(Unit) {
                        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                            if (viewModel.overlay.value is Overlay.None && !drawer.isVisible) {
                                hideKeyboard()
                            }
                        }
                    }

                    // The drawer's search field stays focused behind the closed panel, so clear it on close.
                    LaunchedEffect(drawer.isVisible) {
                        if (!drawer.isVisible) {
                            viewModel.clearQuery()
                            hideKeyboard()
                        }
                    }

                    // Back is disabled when nothing is open: swallowing it would make the launcher feel broken.
                    BackHandler(enabled = drawer.isVisible || overlay != Overlay.None) {
                        if (drawer.isVisible) drawer.close()
                        if (overlay != Overlay.None) {
                            viewModel.clearQuery()
                            viewModel.showOverlay(Overlay.None)
                        }
                    }

                    // The chosen pack's own name, which only the package manager knows.
                    var iconPackLabel by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(state.settings.appearance.iconPack) {
                        val chosen = state.settings.appearance.iconPack
                        iconPackLabel = if (chosen == null) {
                            null
                        } else {
                            withContext(Dispatchers.Default) {
                                viewModel.icons.iconPacks().firstOrNull { it.packageName == chosen }?.label
                            }
                        }
                    }

                    val homeAction: (HomeAction) -> Unit = { action ->
                        when (action) {
                            HomeAction.OpenSearch -> viewModel.showOverlay(Overlay.Search)
                            HomeAction.OpenSettings -> viewModel.showOverlay(Overlay.Settings())
                            HomeAction.ToggleEditing -> {
                                feedback.tick()
                                viewModel.setEditing(!editing)
                            }
                            HomeAction.RandomWallpaper -> viewModel.wallpaper.showRandom()
                            is HomeAction.OpenApp -> viewModel.launchByKey(action.componentKey)
                            is HomeAction.Phone ->
                                if (viewModel.runPhoneAction(action.binding)) externalScreens.openAccessibilitySettings()
                        }
                    }
                    val gestures = rememberHomeGestureHandler(
                        settings = state.settings.gestures,
                        drawer = drawer,
                        glow = swipeGlow,
                        beginSlider = viewModel::beginPhoneSlider,
                        onAction = homeAction,
                    )
                    // One stable lambda, so the static local does not redraw every widget per recomposition.
                    val currentHomeAction by rememberUpdatedState(homeAction)
                    val widgetAction = remember(drawer) { { binding: GestureBinding -> perform(binding, drawer, currentHomeAction) } }
                    // Read from the store when it arrives: on a cold start the screen's settings are still the defaults.
                    LaunchedEffect(drawer) {
                        cameraDoubleTapped.receiveAsFlow().collect {
                            perform(viewModel.storedCameraGesture(), drawer, currentHomeAction)
                        }
                    }

                    CompositionLocalProvider(LocalWidgetAction provides widgetAction) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Palvera draws the wallpaper itself so the subject lines up in front of the widgets.
                        (depthOnScreen as? DepthState.Ready)?.let { ready ->
                            DepthBackground(
                                background = ready.background,
                                blurAvailable = isWallpaperBlurAvailable(),
                                progress = windowBlur,
                            )
                        }
                        // Drawn here, not by the engine, whose frames flickered under the window's blur.
                        TurnBackdrop(
                            stills = remember(state.settings.wallpaper) { viewModel.wallpaper.turnBackdropStills(state.settings.wallpaper) },
                            load = viewModel.wallpaper::turnBackdrop,
                            blurAvailable = isWallpaperBlurAvailable(),
                            progress = windowBlur,
                        )
                        // A dialog is its own window, so it shows above the deck and settings alike.
                        if (sorting.isNotEmpty()) {
                            WallpaperSortDialog(
                                candidates = sorting,
                                preview = viewModel.wallpaper::preview,
                                onAdd = viewModel.wallpaper::finishSorting,
                                onCancel = { viewModel.wallpaper.finishSorting(emptyList()) },
                            )
                        }
                        // The deck covers the whole screen, so home is not composed behind it.
                        if (overlay is Overlay.WallpaperDeck) {
                            WallpaperDeck(
                                // Only the turned screen's own library: the other one is not for this wall.
                                entries = state.settings.wallpaper.entriesFor(orientationOf(LocalConfiguration.current)),
                                onWallId = state.settings.wallpaper.homeEntryId,
                                actions = DeckActions(
                                    loadPicture = viewModel.wallpaper::thumbnail,
                                    nameOf = viewModel.wallpaper::nameOf,
                                    videoFile = viewModel.wallpaper::videoFile,
                                    // A Lock target left by the settings' Set dialog falls back to home.
                                    onSet = { id ->
                                        val target = state.settings.wallpaper.target
                                        viewModel.wallpaper.set(id, if (target == WallpaperTarget.Lock) WallpaperTarget.Home else target)
                                    },
                                    onAdd = { pickers.pickWallpapers() },
                                    onClose = { viewModel.showOverlay(Overlay.None) },
                                ),
                            )
                            return@Box
                        }
                        val settingsOverlay = overlay as? Overlay.Settings
                        if (settingsOverlay != null) {
                            SettingsScreen(
                                context = SettingsContext(
                                    settings = state.settings,
                                    apps = state.visibleApps,
                                    hiddenCount = state.customizations.hiddenKeys.size,
                                    hasContactPermission = viewModel.hasContactPermission(),
                                    onChange = viewModel::updateSettings,
                                    onRequestContactPermission = pickers::requestContacts,
                                    icons = IconSetup(
                                        packLabel = iconPackLabel,
                                        previewApps = remember(state.visibleApps, state.settings.menu.favourites) {
                                            viewModel.icons.previewApps()
                                        },
                                        packs = { withContext(Dispatchers.Default) { viewModel.icons.iconPacks() } },
                                        packSamples = { pack, edge ->
                                            withContext(Dispatchers.Default) { viewModel.icons.iconPackSamples(pack, edge) }
                                        },
                                        onPickPack = viewModel.icons::setIconPack,
                                        shapeSample = { shape, edge ->
                                            withContext(Dispatchers.Default) { viewModel.icons.iconSampleWith(shape, edge) }
                                        },
                                        styleSample = { style, edge ->
                                            withContext(Dispatchers.Default) { viewModel.icons.iconSampleWith(style, edge) }
                                        },
                                    ),
                                    labelForKey = { key ->
                                        viewModel.appFor(key)
                                            ?.let { state.customizations.labelFor(it) }
                                            .orEmpty()
                                    },
                                    wallpaper = WallpaperActions(
                                        onAdd = { orientation -> pickers.pickWallpapers(orientation) },
                                        onSet = viewModel.wallpaper::set,
                                        onRefit = viewModel.wallpaper::refit,
                                        onDelete = viewModel.wallpaper::delete,
                                        onChange = viewModel.wallpaper::update,
                                        thumbnail = viewModel.wallpaper::thumbnail,
                                        canvasFor = viewModel.wallpaper::canvasFor,
                                        liveActive = liveActive,
                                        onLiveWallpaper = externalScreens::openLiveWallpaper,
                                        onTurnOffLive = viewModel.wallpaper::turnOffLive,
                                        depth = depth,
                                        onRecomputeDepth = viewModel.depth::recompute,
                                        onAskNotifications = pickers::requestNotificationsIfMissing,
                                        playTransition = transitionPreview,
                                    ),
                                    island = IslandSetup(
                                        isServiceEnabled = islandServiceEnabled,
                                        hasNotificationAccess = mediaAccess,
                                        onOpenServiceSettings = externalScreens::openAccessibilitySettings,
                                        onRequestNotificationAccess = externalScreens::openNotificationAccessSettings,
                                        onEnabledChanged = viewModel::setIslandEnabled,
                                    ),
                                    onImportMenuGlyph = pickers::pickMenuGlyph,
                                    ownMenuGlyph = cornerMenu.ownGlyph,
                                    lucide = LucideAccess(
                                        chosen = cornerMenu.lucideGlyph,
                                        search = viewModel.menuGlyph::searchLucide,
                                        vectorOf = viewModel.menuGlyph::lucideVectorOf,
                                    ),
                                    onUploadFont = pickers::pickFont,
                                    onDeleteFont = viewModel.fonts::delete,
                                    onOpenSystemSettings = externalScreens::openSystemSettings,
                                    about = AboutSetup(
                                        version = BuildConfig.VERSION_NAME,
                                        releaseName = BuildConfig.RELEASE_NAME,
                                        running = transferRunning,
                                        onExport = viewModel.transfer::export,
                                        onImport = { uri -> viewModel.transfer.import(uri, ::restartWithImportedSettings) },
                                        onReset = viewModel.transfer::reset,
                                        onDonate = { externalScreens.openWebPage(DONATE_URL) },
                                        onOpenWebsite = { externalScreens.openWebPage(OPENVUTURE_URL) },
                                        onOpenChat = { externalScreens.openWebPage(CHAT_URL) },
                                        onOpenLicense = { externalScreens.openWebPage(LICENSE_URL) },
                                        onOpenSourceCode = { externalScreens.openWebPage(SOURCE_CODE_URL) },
                                        onStartOnboarding = firstStartLaunchers::startAgain,
                                        hasUpdateCheck = BuildConfig.HAS_UPDATE_CHECK,
                                        isUpdateCheckOn = isUpdateCheckOn,
                                        onUpdateCheck = viewModel.update::setEnabled,
                                        newerVersion = newestVersion,
                                        onShowUpdate = {
                                            viewModel.update.showAgain()
                                            // The card shows only on the bare home screen.
                                            viewModel.showOverlay(Overlay.None)
                                        },
                                    ),
                                ),
                                appearanceKey = appearanceKey,
                                section = settingsOverlay.section,
                                onNavigate = { section -> viewModel.showOverlay(Overlay.Settings(section)) },
                                onClose = { viewModel.showOverlay(Overlay.None) },
                                blurAvailable = isWallpaperBlurAvailable(),
                                progress = { settingsIn.value },
                            )
                            // Settings report failures (a wallpaper not set), so the snackbar lives here too.
                            SnackbarHost(
                                hostState = snackbarHost,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            ) { data -> Snackbar(snackbarData = data) }
                            return@Box
                        }

                        PalveraRoot(
                            windowSizeClass = calculateWindowSizeClass(this@HomeActivity),
                            state = state,
                            editing = editing,
                            appearanceKey = appearanceKey,
                            actions = PalveraActions(
                                labelFor = { key ->
                                    viewModel.appFor(key)
                                        ?.let { state.customizations.labelFor(it) }
                                        .orEmpty()
                                },
                                onLaunch = { key -> viewModel.appFor(key)?.let(viewModel::launch) },
                                onShowMenu = { key -> viewModel.showOverlay(Overlay.ContextMenu(key)) },
                                onDrop = viewModel::dropItem,
                                onGridResized = viewModel::onScreenMeasured,
                                onAddWidget = { viewModel.showOverlay(Overlay.PickWidget) },
                                widgets = WidgetActions(
                                    onResize = viewModel.widgets::resizeWidget,
                                    minimumCells = viewModel.widgets::minimumCells,
                                    onEdit = viewModel::openEditor,
                                    lastEdited = viewModel.lastEdited,
                                ),
                                // Without the corner button, a long press on empty space is the way into the menu.
                                onGestureEvent = { event ->
                                    val opensMenu = state.settings.menu.hideButton && !editing &&
                                        event is HomeGestureEvent.Fired && event.gesture == HomeGesture.LongPress
                                    if (opensMenu) cornerMenu.open() else gestures(event)
                                },
                                onExitEditing = { viewModel.setEditing(false) },
                                menu = CornerMenuActions(
                                    onFunction = { function ->
                                        when (function) {
                                            MenuFunction.AppsAndSearch -> drawer.open()
                                            MenuFunction.EditHome -> viewModel.setEditing(true)
                                            MenuFunction.Wallpaper -> viewModel.showOverlay(Overlay.WallpaperDeck)
                                            MenuFunction.Settings -> viewModel.showOverlay(Overlay.Settings())
                                        }
                                    },
                                    onLaunch = viewModel::launchByKey,
                                    onShowAppMenu = { key -> viewModel.showOverlay(Overlay.ContextMenu(key)) },
                                    onButtonGesture = { gesture -> gestures(HomeGestureEvent.Fired(gesture)) },
                                ),
                            ),
                            cornerMenu = cornerMenu,
                            depth = depthOnScreen,
                            depthPending = depth is DepthState.Working,
                            // The drawer is translucent: only wallpaper may show through; kept composed under the editor.
                            modifier = Modifier.graphicsLayer {
                                alpha = if (overlay is Overlay.WidgetEditor) 0f else 1f - drawer.progress
                            },
                        )

                        (overlay as? Overlay.WidgetEditor)?.let { open ->
                            WidgetEditorOverlay(
                                viewModel = viewModel,
                                kind = open.kind,
                                state = state,
                                depthBackground = (depth as? DepthState.Ready)?.background,
                                appearanceKey = appearanceKey,
                                lowWindow = calculateWindowSizeClass(this@HomeActivity).heightSizeClass == WindowHeightSizeClass.Compact,
                                onUploadFont = pickers::pickWidgetFont,
                            )
                        }

                        // Without a visible field, a leftover query would narrow the grid with no way to widen it.
                        val drawerFiltering =
                            state.settings.drawer.showSearchField && query.isNotBlank()

                        // A count saved on a device that offers more is held to this one's range.
                        val drawerPitch = drawerPitchFor(state.settings.drawer.columns.coerceIn(drawerColumnChoices()))

                        AppDrawer(
                            state = drawer,
                            content = AppDrawerContent(
                                apps = if (drawerFiltering) {
                                    results.items.filterIsInstance<SearchResult.App>()
                                } else {
                                    state.drawerApps
                                },
                                otherResults = if (drawerFiltering) {
                                    results.items.filterNot { it is SearchResult.App }
                                } else {
                                    emptyList()
                                },
                                query = query,
                                resultsQuery = if (drawerFiltering) results.query else "",
                                labelFor = { state.customizations.labelFor(it.app) },
                                appearanceKey = appearanceKey,
                                iconSize = drawerPitch * state.settings.drawer.spacing.iconShare,
                                pitch = drawerPitch,
                                showLabels = state.settings.drawer.showLabels,
                                showSearchField = state.settings.drawer.showSearchField,
                                focusSearchOnOpen = state.settings.drawer.focusSearchOnOpen,
                            ),
                            actions = AppDrawerActions(
                                onQueryChange = viewModel::onQueryChange,
                                onLaunch = {
                                    viewModel.launch(it.app)
                                    drawer.close()
                                },
                                onOpen = { result ->
                                    viewModel.open(result)
                                    drawer.close()
                                },
                                onLongPress = { viewModel.showOverlay(Overlay.ContextMenu(it.app.componentKey)) },
                                onOpenSettings = {
                                    drawer.close()
                                    viewModel.showOverlay(Overlay.Settings())
                                },
                            ),
                        )

                        SearchOverlay(
                            visible = overlay is Overlay.Search,
                            query = query,
                            results = results.items,
                            resultsQuery = results.query,
                            appearanceKey = appearanceKey,
                            labelFor = { state.customizations.labelFor(it.app) },
                            onQueryChange = viewModel::onQueryChange,
                            onOpen = { result ->
                                viewModel.open(result)
                                viewModel.showOverlay(Overlay.None)
                            },
                            onLongPressApp = { viewModel.showOverlay(Overlay.ContextMenu(it.app.componentKey)) },
                            onDismiss = {
                                viewModel.clearQuery()
                                viewModel.showOverlay(Overlay.None)
                            },
                        )

                        SnackbarHost(
                            hostState = snackbarHost,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) { data -> Snackbar(snackbarData = data) }
                    }
                    }

                    AppOverlays(
                        viewModel = viewModel,
                        overlay = overlay,
                        state = state,
                        appearanceKey = appearanceKey,
                        onOverlayChange = viewModel::showOverlay,
                        onAddWidget = widgetBinding::addWidget,
                    )

                    // Over everything, settings included: the tour can be asked for from there.
                    val firstStart by viewModel.firstStart.screen.collectAsStateWithLifecycle()
                    // On a cold start the screen is chosen after onStart, and after an update the note comes first.
                    val isFirstStartDecided by viewModel.firstStart.isDecided.collectAsStateWithLifecycle()
                    LaunchedEffect(firstStart, isFirstStartDecided) {
                        if (isFirstStartDecided && firstStart == FirstStartScreen.None) viewModel.update.onHomeVisible()
                    }
                    FirstStartLayer(
                        screen = firstStart,
                        setup = firstStartLaunchers.setup,
                        scene = TourScene(
                            cornerButton = cornerMenu.buttonBounds,
                            leftHanded = state.settings.homeScreen.hand == Hand.Left,
                            isAlphabetOn = state.settings.alphabet.enabled,
                            previewDrawer = drawer::dragTo,
                        ),
                        tour = firstStartLaunchers.tour,
                        update = remember { firstStartLaunchers.updateNote(externalScreens::openWebPage, DONATE_URL) },
                    )
                    if (BuildConfig.HAS_UPDATE_CHECK) {
                        // Only on the bare home screen: never over the first start, settings or the drawer.
                        val newerVersion by viewModel.update.available.collectAsStateWithLifecycle()
                        val updateStep by viewModel.update.step.collectAsStateWithLifecycle()
                        // Collected only while started: Android blocks an install dialog opened from the background.
                        val installConfirmation by UpdateInstallReceiver.confirmation.collectAsStateWithLifecycle()
                        LaunchedEffect(installConfirmation) {
                            if (installConfirmation != null) UpdateInstallReceiver.takeConfirmation()?.let(::startActivity)
                        }
                        newerVersion?.takeIf { firstStart == FirstStartScreen.None && overlay == Overlay.None }?.let { version ->
                            val isDownloading = updateStep is UpdateStep.Downloading
                            BackHandler(onBack = if (isDownloading) viewModel.update::cancelDownload else viewModel.update::later)
                            UpdateAvailableNote(
                                versionName = version,
                                step = updateStep,
                                canDownload = viewModel.update.canDownload,
                                onLater = viewModel.update::later,
                                onCancel = viewModel.update::cancelDownload,
                                onDownload = viewModel.update::download,
                                onInstall = {
                                    // Left unanswered, Android's dialog waits in the background; Install brings it back.
                                    val waiting = UpdateInstallReceiver.lastConfirmation
                                    if (updateStep is UpdateStep.Installing && waiting != null) startActivity(waiting) else viewModel.update.install()
                                },
                                onOpenPage = {
                                    viewModel.update.later()
                                    externalScreens.openWebPage(DOWNLOAD_URL)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        /** Opens the island section: whoever taps that notification wants the switch that removes it. */
        const val EXTRA_OPEN_ISLAND_SETTINGS = "com.openvuture.palvera.OPEN_ISLAND_SETTINGS"

        /** Sent by the island: run the camera gesture's action here, where every action can run. */
        const val EXTRA_CAMERA_DOUBLE_TAP = "com.openvuture.palvera.CAMERA_DOUBLE_TAP"

        /** Below this a status bar inset is likely missing; the system's own edge zone is never thinner. */
        private const val STATUS_BAR_EDGE_MIN_DP = 24f

        private const val FOCUS_SETTLE_MS = 150L

        private const val DONATE_URL = "https://ko-fi.com/openvuture"
        private const val OPENVUTURE_URL = "https://openvuture.com/en/"
        private const val LICENSE_URL = "$SOURCE_CODE_URL/blob/main/LICENSE"
        private const val DOWNLOAD_URL = "https://openvuture.com/en/projects/palvera/download/"
    }
}

private fun orientationOf(configuration: Configuration): WallpaperOrientation =
    if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) WallpaperOrientation.Landscape else WallpaperOrientation.Portrait
