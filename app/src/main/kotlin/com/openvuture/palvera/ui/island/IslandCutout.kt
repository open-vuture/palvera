package com.openvuture.palvera.ui.island

import android.graphics.RectF
import android.os.Build
import android.view.View
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.core.view.ViewCompat

/** The camera hole itself (not the padded touch target); keyed on insets too, a cutout can change. */
@Composable
fun rememberCutoutMetrics(): CutoutMetrics? {
    val view = LocalView.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    // Every edge: a 180 degree turn moves a side cutout without changing top or left inset.
    val cutoutInsets = WindowInsets.displayCutout
    val direction = LocalLayoutDirection.current
    val edges = listOf(
        cutoutInsets.getTop(density),
        cutoutInsets.getBottom(density),
        cutoutInsets.getLeft(density, direction),
        cutoutInsets.getRight(density, direction),
    )

    return remember(view, density, configuration, edges) { cutoutMetricsOf(view, density) }
}

private fun cutoutMetricsOf(view: View, density: Density): CutoutMetrics? {
    val hole = holeOf(view) ?: return null

    return with(density) {
        CutoutMetrics(
            centerX = hole.centerX().toInt().toDp(),
            centerY = hole.centerY().toInt().toDp(),
            width = hole.width().toInt().toDp(),
            height = hole.height().toInt().toDp(),
        )
    }
}

/** Cutout path first (API 31+): boundingRects is the safe area, far taller than the hole. */
private fun holeOf(view: View): RectF? {
    val insets = ViewCompat.getRootWindowInsets(view) ?: return null

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        view.rootWindowInsets?.displayCutout?.cutoutPath?.let { path ->
            val bounds = RectF()
            path.computeBounds(bounds, true)
            if (!bounds.isEmpty) return bounds
        }
    }

    val cutout = insets.displayCutout ?: return null

    // A device with more than one has one people think of as "the camera": the biggest.
    val largest = cutout.boundingRects.maxByOrNull { it.width().toLong() * it.height().toLong() }
    return largest?.let { RectF(it) }
}

/** No cutout: the status bar still owns its touch region, so the capsule must clear it. */
@Composable
fun rememberStatusBarHeight(): Dp {
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.getTop(density)

    return with(density) { top.toDp() }
}
