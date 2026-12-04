package com.openvuture.palvera.ui.home

import android.view.View
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.openvuture.palvera.ui.theme.GestureMetrics

/** Camera rect in window coords, padded and carried below the status bar, which swallows cutout taps. */
@Composable
fun rememberCutoutBounds(): Rect? {
    val view = LocalView.current
    val density = LocalDensity.current
    val cutoutInsets = WindowInsets.displayCutout

    // Keyed on the inset: it is what changes on rotation or window resize.
    val top = cutoutInsets.getTop(density)
    val left = cutoutInsets.getLeft(density, LocalLayoutDirection.current)

    return remember(view, density, top, left) { cutoutBoundsOf(view, density) }
}

private fun cutoutBoundsOf(view: View, density: Density): Rect? {
    val insets = ViewCompat.getRootWindowInsets(view) ?: return null
    val cutout = insets.displayCutout ?: return null
    val rects = cutout.boundingRects
    if (rects.isEmpty()) return null

    // Devices with more than one cutout have one that people actually tap at.
    val largest = rects.maxBy { it.width().toLong() * it.height().toLong() }
    val margin = with(density) { GestureMetrics.cutoutTouchMargin.toPx() }

    // Above this is the status bar's own touch region; the reachable target starts here.
    val statusBarBottom = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
    val reach = with(density) { GestureMetrics.cutoutTouchReach.toPx() }

    return Rect(
        left = largest.left - margin,
        top = largest.top - margin,
        right = largest.right + margin,
        bottom = maxOf(largest.bottom.toFloat(), statusBarBottom.toFloat()) + reach,
    )
}
