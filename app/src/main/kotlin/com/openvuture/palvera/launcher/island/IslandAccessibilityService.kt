package com.openvuture.palvera.launcher.island

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.openvuture.palvera.data.IslandSettings
import com.openvuture.palvera.palvera
import com.openvuture.palvera.ui.island.IslandHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Accessibility service only for its window layer (above lock screen and status bar); reads nothing. */
class IslandAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var controller: IslandController
    private lateinit var host: IslandHost
    private lateinit var shownState: StateFlow<IslandState>

    /** The settings as last read, for the checks that happen when a broadcast arrives. */
    private var island = IslandSettings()

    /** Whether this is a moment to show anything, for reasons other than what there is to say. */
    private val allowed = MutableStateFlow(false)

    private val screenState = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // No lock screen means no USER_PRESENT, so screen-on unlocked counts as back.
            val isBack = when (intent?.action) {
                Intent.ACTION_USER_PRESENT -> true
                Intent.ACTION_SCREEN_ON -> !isDeviceLocked()
                else -> false
            }
            if (isBack) controller.unmuteAll()
            allowed.value = mayShowNow()
        }
    }

    /** Built here, not in onCreate: no window token for the overlay before the service is connected. */
    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = this
        if (::controller.isInitialized) return

        val container = palvera
        val islandSettings = container.store.settings.map { it.island }.distinctUntilChanged()

        controller = IslandController(
            context = this,
            scope = scope,
            settings = islandSettings,
            nowPlaying = container.nowPlaying,
        )
        controller.start()

        // At home the island is always there while it is on, empty if need be; over apps only with something to show.
        shownState = combine(controller.state, allowed, HomePresence.atHome) { state, mayShow, atHome ->
            when {
                !mayShow -> IslandState.Hidden
                state == IslandState.Hidden && atHome -> IslandState.Resting
                else -> state
            }
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, IslandState.Hidden)

        host = IslandHost(
            context = this,
            container = container,
            scope = scope,
            state = shownState,
            discreet = combine(HomePresence.atHome, HomePresence.systemUiOver) { atHome, systemUiOver ->
                !atHome || systemUiOver
            }.stateIn(scope, SharingStarted.Eagerly, !HomePresence.atHome.value || HomePresence.systemUiOver.value),
            onToggleExpanded = controller::toggleExpanded,
            onDismiss = controller::dismiss,
            onSwipeAway = controller::swipeAway,
            onTurnPage = controller::turnPage,
        )

        ContextCompat.registerReceiver(
            this,
            screenState,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        scope.launch { followSettings(islandSettings) }
        scope.launch { showWhatThereIsToShow() }

        Log.i(TAG, "island connected")
    }

    /** Nothing arrives here: the service declares no event types. */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    /** Nothing to interrupt: the service provides no feedback to interrupt. */
    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        allowed.value = mayShowNow()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        // The user switched the service off, which is the only way here.
        if (connected === this) connected = null
        runCatching { unregisterReceiver(screenState) }
        if (::host.isInitialized) host.detach()
        scope.cancel()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (connected === this) connected = null
        super.onDestroy()
    }

    private suspend fun followSettings(
        islandSettings: kotlinx.coroutines.flow.Flow<IslandSettings>,
    ) {
        islandSettings.collect { latest ->
            island = latest
            allowed.value = mayShowNow()
        }
    }

    /** What to show and whether now is the moment stay apart, or the capsule reappears on unlock. */
    private suspend fun showWhatThereIsToShow() {
        // The empty capsule lets every touch through; home's own recogniser takes the camera double tap under it.
        shownState.collectLatest { state ->
            Log.i(TAG, "island state ${state::class.simpleName}")
            if (state == IslandState.Hidden) {
                host.detach()
                return@collectLatest
            }
            // The window manager can refuse for a moment (unlocking, a rebind): try again rather than stay gone.
            while (!host.attach(touchable = state != IslandState.Resting)) {
                Log.w(TAG, "window refused, trying again")
                delay(ATTACH_RETRY_MS)
            }
        }
    }

    private fun mayShowNow(): Boolean {
        if (!island.enabled || !island.hasAnySource) return false

        // A tablet's natural orientation is landscape; applying this there would hide the island for good.
        val isPhone = resources.configuration.smallestScreenWidthDp < TABLET_WIDTH_DP
        if (island.hideInLandscape && isPhone &&
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        ) {
            return false
        }

        // No keyguard check: this window layer is why the island can be on the lock screen.
        if (!island.onLockScreen && isDeviceLocked()) return false

        return true
    }

    private fun isDeviceLocked(): Boolean {
        val keyguard = getSystemService(android.app.KeyguardManager::class.java)
        return keyguard?.isKeyguardLocked == true
    }

    companion object {
        private const val TAG = "IslandService"

        @Volatile private var connected: IslandAccessibilityService? = null

        /** False while the service is off or on Android 8: the lock action came with 9. */
        fun lockScreen(): Boolean {
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.P) return false
            return connected?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
        }

        private const val ATTACH_RETRY_MS = 2_000L

        /** The same 600dp `WindowWidthSizeClass` calls the boundary between compact and medium. */
        private const val TABLET_WIDTH_DP = 600

        /** Matches the full component, not the package, in the colon-separated secure setting. */
        fun isEnabled(context: Context): Boolean {
            val expected = android.content.ComponentName(
                context.applicationContext,
                IslandAccessibilityService::class.java,
            )

            val enabled = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()

            return enabled.split(':').any {
                android.content.ComponentName.unflattenFromString(it) == expected
            }
        }
    }
}
