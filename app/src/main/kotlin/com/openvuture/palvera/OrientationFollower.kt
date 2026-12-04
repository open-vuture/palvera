package com.openvuture.palvera

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.openvuture.palvera.launcher.live.OverlayOrientation
import com.openvuture.palvera.launcher.live.TurnAngle
import com.openvuture.palvera.ui.PalveraViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Home window's side of a turn; an activity field fed onConfigurationChanged and start(). */
class OrientationFollower(
    private val activity: ComponentActivity,
    private val viewModel: () -> PalveraViewModel,
) {
    private var lastOrientation = Configuration.ORIENTATION_UNDEFINED

    fun start() {
        // Jump cut while the engine follows a turn; the system's turned screenshot reads as a spin.
        activity.lifecycleScope.launch { TurnAngle.available.collect(::useTurnRotation) }
        // Held while the picture turns or an overlay fades aside; then the launcher switches itself.
        activity.lifecycleScope.launch {
            OverlayOrientation.inputs()
                .map(OverlayOrientation::decide)
                .distinctUntilChanged()
                .collect { request ->
                    TurnAngle.trace { "home: request $request" }
                    logIfSlow("requestedOrientation $request") { activity.requestedOrientation = request.toScreenOrientation() }
                }
        }
    }

    fun onConfigurationChanged(newConfig: Configuration) {
        TurnAngle.trace { "home: configuration orientation ${newConfig.orientation}" }
        if (newConfig.orientation != lastOrientation) {
            lastOrientation = newConfig.orientation
            viewModel().wallpaper.onOrientationChanged()
            viewModel().depth.onHomeVisible()
            reportFrameInNewOrientation(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE)
        }
    }

    /** Tells the wallpaper the new-orientation frame is committed; pre-Android 10 relies on its timeout. */
    private fun reportFrameInNewOrientation(landscape: Boolean) {
        TurnAngle.publishHomeFrame(null)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        activity.window.decorView.viewTreeObserver.registerFrameCommitCallback { TurnAngle.publishHomeFrame(landscape) }
        activity.window.decorView.invalidate()
    }

    /** Jump cut when the live wallpaper follows a turn, or the system rotation plays as a second jump. */
    private fun useTurnRotation(levelTurn: Boolean) {
        val window = activity.window
        val wanted = if (levelTurn) {
            WindowManager.LayoutParams.ROTATION_ANIMATION_JUMPCUT
        } else {
            WindowManager.LayoutParams.ROTATION_ANIMATION_ROTATE
        }
        if (window.attributes.rotationAnimation != wanted) {
            logIfSlow("rotationAnimation=$wanted") { window.attributes = window.attributes.apply { rotationAnimation = wanted } }
        }
    }

    /** Times a window call made mid-turn on the main thread: one held the screen for 0.3 s on a Pixel. */
    private inline fun logIfSlow(what: String, call: () -> Unit) {
        val started = SystemClock.uptimeMillis()
        call()
        val took = SystemClock.uptimeMillis() - started
        if (took > SLOW_WINDOW_CALL_MS) Log.w(TAG, "$what took $took ms on the main thread")
    }

    private companion object {
        /** The activity's tag, as before this was split out of it. */
        const val TAG = "HomeActivity"
        const val SLOW_WINDOW_CALL_MS = 16L
    }
}

/** The display turns against the hand: a phone turned clockwise (90) shows reverse landscape. */
private fun OverlayOrientation.Request.toScreenOrientation(): Int = when (this) {
    OverlayOrientation.Request.Free -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    OverlayOrientation.Request.Held -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
    is OverlayOrientation.Request.At -> when {
        upright > 0f -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        upright < 0f -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
}
