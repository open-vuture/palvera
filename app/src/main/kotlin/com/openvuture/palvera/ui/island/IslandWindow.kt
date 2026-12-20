package com.openvuture.palvera.ui.island

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy

/** Sized to the capsule, and to the screen only while opened: a window eats every touch inside its bounds. */
class IslandWindow(private val context: Context) {

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var owners: IslandOwners? = null
    private var view: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null

    val isShowing: Boolean get() = view != null

    /** Idempotent; false when the window manager refuses, i.e. the accessibility service was turned off. */
    fun show(bounds: WindowBounds, touchable: Boolean, content: @Composable () -> Unit): Boolean {
        if (view != null) {
            setTouchable(touchable)
            resize(bounds)
            return true
        }

        val layout = layoutParamsFor(bounds)
        if (!touchable) layout.flags = layout.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val owner = IslandOwners()

        val root = ComposeView(context).apply {
            // A hand-added window never signals its lifecycle, so tie disposal to the owner below.
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent(content)
        }

        owner.attachTo(root)

        return try {
            windowManager.addView(root, layout)
            owners = owner
            view = root
            params = layout
            true
        } catch (e: WindowManager.BadTokenException) {
            // Permission revoked, or a manufacturer that refuses overlays outright.
            Log.w(TAG, "window manager refused the island", e)
            owner.detach()
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "not allowed to put a window up; the service is no longer enabled", e)
            owner.detach()
            false
        }
    }

    /** Skips unchanged bounds: a redundant relayout per frame makes the 180ms transition stutter. */
    fun resize(bounds: WindowBounds) {
        val layout = params ?: return
        val target = view ?: return

        if (layout.width == bounds.width &&
            layout.height == bounds.height &&
            layout.x == bounds.x &&
            layout.y == bounds.y
        ) {
            return
        }

        layout.width = bounds.width
        layout.height = bounds.height
        layout.x = bounds.x
        layout.y = bounds.y

        try {
            windowManager.updateViewLayout(target, layout)
        } catch (e: IllegalArgumentException) {
            // The view is no longer attached: the service was stopped between the two calls.
            Log.w(TAG, "cannot resize a window that is gone", e)
        }
    }

    /** An empty capsule lets every touch through, so the status bar can still be pulled down over it. */
    fun setTouchable(touchable: Boolean) {
        val layout = params ?: return
        val target = view ?: return
        val flags = if (touchable) {
            layout.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            layout.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (flags == layout.flags) return
        layout.flags = flags

        try {
            windowManager.updateViewLayout(target, layout)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "cannot change touch on a window that is gone", e)
        }
    }

    /** Safe to call when it is already gone. */
    fun hide() {
        val target = view ?: return

        // Destroyed first, so the composition cancels its effects while its window still exists.
        owners?.detach()

        try {
            windowManager.removeView(target)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "island window was already gone", e)
        }

        owners = null
        view = null
        params = null
    }

    private fun layoutParamsFor(bounds: WindowBounds) = WindowManager.LayoutParams().apply {
        width = bounds.width
        height = bounds.height
        x = bounds.x
        y = bounds.y

        // Accessibility overlay layers above status bar and lock screen; needs the service's own context.
        type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        format = PixelFormat.TRANSLUCENT
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL

        // NOT_FOCUSABLE leaves keys and back to the app below; LAYOUT_* lets it sit level with the status bar.
        flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        // No FLAG_SHOW_WHEN_LOCKED: z-order follows the type, and this type is already above the keyguard.

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // The system's own move animation trailed the capsule's and made it lurch on every resize.
            setCanPlayMoveAnimation(false)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Without this the window stops at the cutout the capsule is meant to hug.
            layoutInDisplayCutoutMode =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Lays the window out ignoring the system bars, like LAYOUT_NO_LIMITS on older versions.
            fitInsetsTypes = 0
        }
    }

    private companion object {
        const val TAG = "IslandWindow"
    }
}

/** The window's box in pixels: what the window manager takes, unlike the Dp the capsule is in. */
data class WindowBounds(
    val width: Int,
    val height: Int,
    /** Offset from the screen's horizontal centre, because the window is centre-gravity. */
    val x: Int,
    /** Distance from the top edge. The capsule is centred on the camera, not flush with the top. */
    val y: Int,
) {
    companion object {
        /** The opened panel's window: taps outside the capsule land here and close it, not in the app. */
        val FULL_SCREEN = WindowBounds(
            width = WindowManager.LayoutParams.MATCH_PARENT,
            height = WindowManager.LayoutParams.MATCH_PARENT,
            x = 0,
            y = 0,
        )
    }
}
