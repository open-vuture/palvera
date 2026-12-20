package com.openvuture.palvera.ui.island

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.ContextThemeWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.PalveraContainer
import com.openvuture.palvera.R
import com.openvuture.palvera.data.FontChoice
import com.openvuture.palvera.data.Settings
import com.openvuture.palvera.HomeActivity
import com.openvuture.palvera.data.isPhoneControl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.openvuture.palvera.launcher.FontLibrary
import com.openvuture.palvera.launcher.UploadedFont
import com.openvuture.palvera.launcher.WallpaperColorSource
import com.openvuture.palvera.launcher.WallpaperTones
import com.openvuture.palvera.launcher.island.IslandContent
import com.openvuture.palvera.launcher.island.IslandEvent
import com.openvuture.palvera.launcher.island.IslandState
import com.openvuture.palvera.ui.theme.PalveraTheme
import com.openvuture.palvera.ui.theme.wallpaperBrightnessOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/** Everything between the service (when) and the capsule (what it takes to draw). */
class IslandHost(
    private val context: Context,
    private val container: PalveraContainer,
    /** The service's own scope, so everything below dies when the service does. */
    private val scope: CoroutineScope,
    private val state: StateFlow<IslandState>,
    /** True over another app: the island then rests as a ring round the camera. */
    private val discreet: StateFlow<Boolean>,
    private val onToggleExpanded: () -> Unit,
    /** Closes the panel; the page stays. */
    private val onDismiss: () -> Unit,
    private val onSwipeAway: (key: String) -> Unit,
    private val onTurnPage: (Int) -> Unit,
) {

    /** Explicit app theme: a service context has none, and Compose reads colours from it. */
    private val themed = ContextThemeWrapper(context, R.style.Theme_Palvera)

    private val window = IslandWindow(themed)

    /** On the service's scope: the application scope leaked the service and its wallpaper listener. */
    private val tones: StateFlow<WallpaperTones> = WallpaperColorSource(context)
        .observeTones()
        .stateIn(scope, SharingStarted.WhileSubscribed(TONES_TIMEOUT_MS), WallpaperTones())

    private val actions = IslandActions(
        onToggle = onToggleExpanded,
        onPlayPause = container::playPause,
        onNext = container::next,
        onPrevious = container::previous,
        onOpen = ::open,
        onSwipeAway = onSwipeAway,
        onTurnPage = onTurnPage,
        onDismiss = onDismiss,
        onCameraDoubleTap = ::runCameraGesture,
    )

    /** Puts the capsule up; false when the window manager refused (overlay permission revoked). */
    fun attach(touchable: Boolean): Boolean {
        if (window.isShowing) {
            window.setTouchable(touchable)
            return true
        }

        return window.show(startingBounds(), touchable) {
            IslandWindowContent(
                container = container,
                state = state,
                discreet = discreet,
                tones = tones,
                actions = actions,
                onBounds = window::resize,
            )
        }
    }

    fun detach() {
        window.hide()
    }

    /** Phone controls run right here, over whatever app is open; the rest need the home screen. */
    private fun runCameraGesture() {
        scope.launch {
            val binding = container.store.settings.first().gestures.cutoutTap
            if (binding.action.isPhoneControl) {
                container.phone.perform(binding)?.let { Log.w(TAG, "camera gesture ${binding.action} did not run: $it") }
                return@launch
            }
            val home = Intent(context, HomeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(HomeActivity.EXTRA_CAMERA_DOUBLE_TAP, true)
            context.startActivity(home)
        }
    }

    /** Notifications open their own intent, the player opens its app, the rest open nothing. */
    private fun open(event: IslandEvent) {
        when (val content = event.content) {
            is IslandContent.Notification -> content.open?.let { send(it) }
            is IslandContent.Media -> openPackage(content.nowPlaying.packageName)
            else -> Unit
        }
        onDismiss()
    }

    private fun send(intent: PendingIntent) {
        try {
            intent.send()
        } catch (e: PendingIntent.CanceledException) {
            // The app withdrew the notification between the draw and the tap.
            Log.w(TAG, "notification intent was already cancelled", e)
        }
    }

    private fun openPackage(packageName: String) {
        val intent = context.packageManager
            .getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return

        context.startActivity(intent)
    }

    /** Starts full width and tall so the window overlaps the cutout; otherwise it reports none. */
    private fun startingBounds(): WindowBounds {
        val metrics = context.resources.displayMetrics
        return WindowBounds(
            width = metrics.widthPixels,
            height = (STARTING_HEIGHT_DP * metrics.density).toInt(),
            x = 0,
            y = 0,
        )
    }

    private companion object {
        const val TAG = "IslandHost"
        const val STARTING_HEIGHT_DP = 200f

        /** Long enough to survive the capsule going away and coming back within a few seconds. */
        const val TONES_TIMEOUT_MS = 5_000L
    }
}

/** The themed capsule; theme inputs are flows, collected here as the only composition. */
@Composable
private fun IslandWindowContent(
    container: PalveraContainer,
    state: StateFlow<IslandState>,
    discreet: StateFlow<Boolean>,
    tones: StateFlow<WallpaperTones>,
    actions: IslandActions,
    onBounds: (WindowBounds) -> Unit,
) {
    val settings by container.store.settings.collectAsState(Settings())
    val wallpaperTones by tones.collectAsState()
    val islandState by state.collectAsState()
    val overAnApp by discreet.collectAsState()
    // No view model here, so it loads its uploaded fonts itself off main, keyed by the font id.
    val context = LocalContext.current
    val headingFont = settings.appearance.headingFont
    val bodyFont = settings.appearance.bodyFont
    var uploadedFonts by remember { mutableStateOf(emptyList<UploadedFont>()) }
    LaunchedEffect(headingFont, bodyFont) {
        val ids = listOf(headingFont, bodyFont).filterIsInstance<FontChoice.Uploaded>().map { it.id }.distinct()
        uploadedFonts = withContext(Dispatchers.IO) {
            val library = FontLibrary(context.filesDir, context.contentResolver)
            ids.mapNotNull(library::find)
        }
    }

    PalveraTheme(
        themeMode = settings.appearance.theme,
        colorSource = settings.appearance.colorSource,
        customAccent = settings.appearance.customAccent,
        wallpaperStrength = settings.appearance.wallpaperStrength,
        wallpaperBrightness = wallpaperBrightnessOf(wallpaperTones.primary),
        wallpaperTones = wallpaperTones,
        headingFont = headingFont,
        bodyFont = bodyFont,
        uploadedFonts = uploadedFonts,
    ) {
        IslandCapsule(
            state = islandState,
            cutout = rememberCutoutMetrics(),
            screenWidth = LocalConfiguration.current.screenWidthDp.dp,
            placement = settings.island.placement(),
            statusBarHeight = rememberStatusBarHeight(),
            actions = actions,
            onBounds = onBounds,
            discreet = overAnApp,
            cameraDoubleTap = settings.gestures.cutoutTap.isBound,
        )
    }
}
