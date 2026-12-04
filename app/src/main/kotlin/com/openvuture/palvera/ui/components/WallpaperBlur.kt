package com.openvuture.palvera.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalView
import com.openvuture.palvera.ui.theme.DrawerMetrics
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.function.Consumer
import kotlin.math.roundToInt

/** Window.setBackgroundBlurRadius (API 31+): Modifier.blur cannot reach the system-drawn wallpaper. */
@Composable
fun WallpaperBlur(enabled: Boolean, progress: () -> Float) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    ApplyWindowBlur(enabled, progress)
}

/** Live value, not a version check: the compositor, user or battery saver can turn blur off. */
@Composable
fun isWallpaperBlurAvailable(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    return crossWindowBlurEnabled()
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun ApplyWindowBlur(enabled: Boolean, progress: () -> Float) {
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window } ?: return

    LaunchedEffect(window, enabled) {
        if (!enabled) {
            window.setBackgroundBlurRadius(0)
            return@LaunchedEffect
        }
        // Quantised so a drag reaches the window manager rarely; each call costs a window relayout.
        snapshotFlow(progress)
            .map { (it * DrawerMetrics.BLUR_STEPS).roundToInt() }
            .distinctUntilChanged()
            .collect { step ->
                window.setBackgroundBlurRadius(
                    step * DrawerMetrics.BLUR_RADIUS_PX / DrawerMetrics.BLUR_STEPS,
                )
            }
    }

    // A window left blurred reads as a stuck frame behind the home screen.
    DisposableEffect(window) {
        onDispose { window.setBackgroundBlurRadius(0) }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun crossWindowBlurEnabled(): Boolean {
    val view = LocalView.current
    val windowManager = remember(view) {
        view.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }
    var available by remember(windowManager) {
        mutableStateOf(windowManager.isCrossWindowBlurEnabled)
    }

    DisposableEffect(windowManager) {
        val listener = Consumer<Boolean> { enabled -> available = enabled }
        windowManager.addCrossWindowBlurEnabledListener(listener)
        onDispose { windowManager.removeCrossWindowBlurEnabledListener(listener) }
    }
    return available
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
