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

enum class CapsuleSize { Idle, Compact, Expanded }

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

    // Room is added to both sides because the camera sits in the middle.
    val compactWidth = ((cutout?.width ?: 0.dp) +
        (IslandMetrics.flank + IslandMetrics.compactTextWidth) * 2)
        .coerceAtLeast(idleWidth)

    val width = when (size) {
        CapsuleSize.Idle -> idleWidth

        // A forced width applies only to the resting capsule.
        CapsuleSize.Compact -> compactWidth

        // Never narrower than the compact state, or opening makes the capsule shrink.
        CapsuleSize.Expanded -> maxOf(IslandMetrics.expandedWidth, compactWidth)
    }.coerceAtMost(available)

    val centerY = cutout?.centerY ?: (statusBarHeight / 2)

    val height = when (size) {
        CapsuleSize.Expanded -> collapsedHeight + expandedContentHeight
        else -> collapsedHeight
    }

    // The clamp is last so a nudge never pushes the capsule off screen.
    val left = (centerX - width / 2 + placement.offsetX)
        .coerceIn(IslandMetrics.edgeMargin, screenWidth - IslandMetrics.edgeMargin - width)

    // Centred on the camera, never past the top edge.
    val top = (centerY - collapsedHeight / 2 + placement.offsetY).coerceAtLeast(0.dp)

    return CapsuleBounds(left = left, top = top, width = width, height = height)
}

/** The one place where [IslandSettings.AUTOMATIC] becomes "not set". */
fun IslandSettings.placement() = IslandPlacement(
    width = widthDp.takeIf { it != IslandSettings.AUTOMATIC }?.dp,
    height = heightDp.takeIf { it != IslandSettings.AUTOMATIC }?.dp,
    offsetX = offsetXDp.dp,
    offsetY = offsetYDp.dp,
)
