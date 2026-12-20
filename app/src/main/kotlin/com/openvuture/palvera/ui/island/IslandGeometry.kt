package com.openvuture.palvera.ui.island

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.IslandSettings
import com.openvuture.palvera.ui.theme.IslandMetrics

/** The hole, not the padded safe-area rect, which makes the capsule half again too tall. */
data class CutoutMetrics(
    val centerX: Dp,
    val centerY: Dp,
    val width: Dp,
    val height: Dp,
)

/** Ring: resting over another app, shrunk into the camera with only a thin ring round it. */
enum class CapsuleSize { Ring, Idle, Expanded }

/** Null width or height means derive it; offsets nudge the result. */
data class IslandPlacement(
    val width: Dp? = null,
    val height: Dp? = null,
    val offsetX: Dp = 0.dp,
    val offsetY: Dp = 0.dp,
)

/** Drawn and touchable box are the same; the accessibility overlay gets every top tap. */
data class CapsuleBounds(
    val left: Dp,
    val top: Dp,
    val width: Dp,
    val height: Dp,
)

/** Pure, so the layout is testable; no cutout gets a centred minimum-width pill. */
fun capsuleBounds(
    size: CapsuleSize,
    cutout: CutoutMetrics?,
    screenWidth: Dp,
    statusBarHeight: Dp,
    /** Ignored for the two collapsed sizes. */
    expandedContentHeight: Dp = IslandMetrics.expandedTextHeight,
    /** What the user overruled. Everything it leaves null is worked out from the camera. */
    placement: IslandPlacement = IslandPlacement(),
): CapsuleBounds {
    val centerX = cutout?.centerX ?: (screenWidth / 2)

    if (size == CapsuleSize.Ring) return ringBounds(cutout, centerX, screenWidth, statusBarHeight, placement)

    // A constant: the platform's two hole-size answers disagree with the hardware.
    val collapsedHeight = placement.height ?: IslandMetrics.collapsedHeight

    // The width follows the fixed height so it reads as a capsule, not a blob.
    val narrowest = maxOf(
        IslandMetrics.minimumWidth,
        collapsedHeight * IslandMetrics.MINIMUM_ASPECT,
    )

    val idleWidth = placement.width
        ?: cutout?.let { it.width + IslandMetrics.flank * 2 }?.coerceAtLeast(narrowest)
        ?: narrowest

    val available = screenWidth - IslandMetrics.edgeMargin * 2

    val centerY = cutout?.centerY ?: (statusBarHeight / 2)

    // Centred on the camera, never past the top edge.
    val top = (centerY - collapsedHeight / 2 + placement.offsetY).coerceAtLeast(0.dp)

    val width = when (size) {
        // Returned early above; listed so the when stays exhaustive.
        CapsuleSize.Ring, CapsuleSize.Idle -> idleWidth.coerceAtMost(available)

        // The whole screen, as far from the sides as from the top (user, 2026-12-19).
        CapsuleSize.Expanded -> screenWidth - expandedMargin(top) * 2
    }

    val height = when (size) {
        CapsuleSize.Expanded -> collapsedHeight + expandedContentHeight
        else -> collapsedHeight
    }

    // The clamp is last so a nudge never pushes the capsule off screen.
    val left = if (size == CapsuleSize.Expanded) {
        expandedMargin(top)
    } else {
        (centerX - width / 2 + placement.offsetX)
            .coerceIn(IslandMetrics.edgeMargin, screenWidth - IslandMetrics.edgeMargin - width)
    }

    // Opened, the top gap is the side gap, floored the same way.
    val shownTop = if (size == CapsuleSize.Expanded) expandedMargin(top) else top

    return CapsuleBounds(left = left, top = shownTop, width = width, height = height)
}

/** The opened panel's side gap equals its top gap; a hair of screen stays visible even with the camera at the edge. */
fun expandedMargin(top: Dp): Dp = top.coerceAtLeast(IslandMetrics.expandedMinMargin)

/** A circle just larger than the camera; the user's width and height are for the capsule, not this. */
private fun ringBounds(
    cutout: CutoutMetrics?,
    centerX: Dp,
    screenWidth: Dp,
    statusBarHeight: Dp,
    placement: IslandPlacement,
): CapsuleBounds {
    val hole = cutout?.let { maxOf(it.width, it.height) } ?: IslandMetrics.ringFallbackHole
    val diameter = hole + (IslandMetrics.ringGap + IslandMetrics.ringStroke) * 2
    val centerY = cutout?.centerY ?: (statusBarHeight / 2)

    val left = (centerX - diameter / 2 + placement.offsetX)
        .coerceIn(IslandMetrics.edgeMargin, screenWidth - IslandMetrics.edgeMargin - diameter)
    val top = (centerY - diameter / 2 + placement.offsetY).coerceAtLeast(0.dp)

    return CapsuleBounds(left = left, top = top, width = diameter, height = diameter)
}

/** The one place where [IslandSettings.AUTOMATIC] becomes "not set". */
fun IslandSettings.placement() = IslandPlacement(
    width = widthDp.takeIf { it != IslandSettings.AUTOMATIC }?.dp,
    height = heightDp.takeIf { it != IslandSettings.AUTOMATIC }?.dp,
    offsetX = offsetXDp.dp,
    offsetY = offsetYDp.dp,
)
