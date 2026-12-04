package com.openvuture.palvera.ui.island

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy

/** Sized to the capsule, never the screen: a window eats every touch inside its bounds. */
class IslandWindow(private val context: Context) {

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var owners: IslandOwners? = null
    private var view: IslandRoot? = null
    private var params: WindowManager.LayoutParams? = null

    /** Called when a touch lands outside the capsule, which is how an opened panel closes. */
    var onOutsideTouch: (() -> Unit)? = null

    val isShowing: Boolean get() = view != null

    /** Idempotent; false when the window manager refuses, i.e. the accessibility service was turned off. */
    fun show(bounds: WindowBounds, content: @Composable () -> Unit): Boolean {
        if (view != null) {
            resize(bounds)
            return true
        }

        val layout = layoutParamsFor(bounds)
        val owner = IslandOwners()

        val root = IslandRoot(context).apply {
            onOutsideTouch = { this@IslandWindow.onOutsideTouch?.invoke() }
            // A hand-added window never signals its lifecycle, so tie disposal to the owner below.
            composeView.setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
            )
            composeView.setContent(content)
        }

        // On the root, so the composition finds them by walking up from inside the frame.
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

    /** Safe to call when it is already gone. */
    fun hide() {
        val target = view ?: return

        // Destroyed first, so the composition cancels its effects while its window still exists.
        target.onOutsideTouch = null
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
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        // No FLAG_SHOW_WHEN_LOCKED: z-order follows the type, and this type is already above the keyguard.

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
)

/** ACTION_OUTSIDE reaches no composable, so it is caught here; a wrapper because ComposeView is final. */
private class IslandRoot(context: Context) : FrameLayout(context) {

    val composeView = ComposeView(context)

    var onOutsideTouch: (() -> Unit)? = null

    init {
        addView(
            composeView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            onOutsideTouch?.invoke()
            return true
        }
        return super.dispatchTouchEvent(event)
    }
}
