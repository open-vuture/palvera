package com.openvuture.palvera.ui.island

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.launcher.island.IslandContent
import com.openvuture.palvera.launcher.island.IslandState
import com.openvuture.palvera.ui.theme.IslandMetrics
import com.openvuture.palvera.ui.theme.Motion
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.Radius
import com.openvuture.palvera.ui.theme.Stroke

/** Opaque and bordered because it sits over any app; nothing is drawn behind the camera. */
@Composable
fun IslandCapsule(
    state: IslandState,
    cutout: CutoutMetrics?,
    screenWidth: Dp,
    statusBarHeight: Dp,
    placement: IslandPlacement,
    actions: IslandActions,
    onBounds: (WindowBounds) -> Unit,
    modifier: Modifier = Modifier,
) {
    val event = state.current ?: return

    val size = when (state) {
        is IslandState.Expanded -> CapsuleSize.Expanded
        is IslandState.Compact -> CapsuleSize.Compact
        else -> CapsuleSize.Idle
    }

    // Only the player needs the tall panel; others would float in a box four times their size.
    val panelHeight = if (event.content is IslandContent.Media) {
        IslandMetrics.expandedMediaHeight
    } else {
        IslandMetrics.expandedTextHeight
    }

    val target = capsuleBounds(size, cutout, screenWidth, statusBarHeight, panelHeight, placement)
    val collapsed = capsuleBounds(
        CapsuleSize.Idle,
        cutout,
        screenWidth,
        statusBarHeight,
        placement = placement,
    )
    val collapsedHeight = collapsed.height

    val width by animateDpAsState(target.width, Motion.entering(), label = "islandWidth")
    val height by animateDpAsState(target.height, Motion.entering(), label = "islandHeight")
    val corner by animateDpAsState(
        // A stadium while collapsed, the style guide's large radius once it is a panel.
        if (size == CapsuleSize.Expanded) Radius.island else collapsedHeight / 2,
        Motion.entering(),
        label = "islandCorner",
    )

    val density = LocalDensity.current
    val centerX = (cutout?.centerX ?: (screenWidth / 2)) + placement.offsetX

    val left = leftEdgeFor(centerX, width, screenWidth)

    // The camera is not the capsule's middle once the capsule is pushed back on screen.
    val gapStart = (centerX - (cutout?.width ?: 0.dp) / 2 - left).coerceAtLeast(0.dp)

    // Window follows the animation (it eats touches); keyed on what it reads, or rotation goes stale.
    LaunchedEffect(centerX, screenWidth, density, collapsed.top) {
        snapshotFlow { width to height }.collect { (currentWidth, currentHeight) ->
            val currentLeft = leftEdgeFor(centerX, currentWidth, screenWidth)

            onBounds(
                with(density) {
                    WindowBounds(
                        width = currentWidth.roundToPx(),
                        height = currentHeight.roundToPx(),
                        x = (currentLeft + currentWidth / 2 - screenWidth / 2).roundToPx(),
                        y = collapsed.top.roundToPx(),
                    )
                },
            )
        }
    }

    val swipe = rememberIslandSwipe()

    // A Box, not Modifier.height: a fixed-size window's ComposeView forces min height to full window.
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                // One loop for the whole capsule: two pointerInputs fight over one stream.
                .islandTouch(
                    swipe = swipe,
                    swipeKey = event.key.takeIf { size == CapsuleSize.Expanded },
                    onTap = {
                        if (size == CapsuleSize.Expanded) actions.onOpen(event) else actions.onToggle()
                    },
                    onSwipeAway = actions.onSwipeAway,
                )
                .fillMaxWidth()
                // Drawn height; the rest of the window is transparent reach below the system strip.
                .height(height)
                // Before the background and border, so the whole panel moves and not only its text.
                .islandSwipeLayer(swipe)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(corner))
                .border(Stroke.border, MaterialTheme.colorScheme.outline, RoundedCornerShape(corner)),
        ) {
            CollapsedRow(
                state = state,
                gapStart = gapStart,
                gapWidth = cutout?.width ?: 0.dp,
                height = collapsedHeight,
                expanded = size == CapsuleSize.Expanded,
            )

            if (size == CapsuleSize.Expanded) {
                IslandPanel(
                    event = event,
                    actions = actions,
                    modifier = Modifier.padding(
                        start = Palvera.space.lg,
                        end = Palvera.space.lg,
                        bottom = Palvera.space.lg,
                    ),
                )
            }
        }
    }
}

/** Text left of the camera, indicator right: the middle has no room around a punch hole. */
@Composable
private fun CollapsedRow(
    state: IslandState,
    gapStart: Dp,
    gapWidth: Dp,
    height: Dp,
    expanded: Boolean,
) {
    val event = state.current ?: return
    val waiting = when (state) {
        is IslandState.Compact -> state.waiting
        is IslandState.Expanded -> state.waiting
        else -> 0
    }

    // A camera near the edge leaves no room left of it; then everything goes right of the hole.
    val leftRoom = gapStart - Palvera.space.md - Palvera.space.sm
    val fitsLeft = leftRoom >= IslandMetrics.glyph

    Row(Modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically) {
        if (fitsLeft) {
            Row(
                Modifier.width(gapStart).padding(start = Palvera.space.md, end = Palvera.space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IslandLeading(event, IslandMetrics.glyph)

                if (state is IslandState.Compact) {
                    Spacer(Modifier.width(Palvera.space.sm))
                    IslandLine(event, Modifier.weight(1f))
                }
            }
        } else {
            Spacer(Modifier.width(gapStart))
        }

        // The camera's own column. Nothing is ever drawn in it.
        Spacer(Modifier.width(gapWidth))

        Row(
            Modifier.weight(1f).padding(start = Palvera.space.sm, end = Palvera.space.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (fitsLeft) Arrangement.End else Arrangement.Start,
        ) {
            if (!fitsLeft) {
                IslandLeading(event, IslandMetrics.glyph)
                Spacer(Modifier.width(Palvera.space.sm))
            }

            // Compact only: an open panel already carries the text.
            if (!fitsLeft && state is IslandState.Compact) {
                IslandLine(event, Modifier.weight(1f))
                Spacer(Modifier.width(Palvera.space.sm))
            }

            IslandTrailing(event = event, waiting = waiting, expanded = expanded)
        }
    }
}

/** Shared by layout and window bounds; a pixel's disagreement misaligns the hole. */
private fun leftEdgeFor(centerX: Dp, width: Dp, screenWidth: Dp): Dp =
    (centerX - width / 2).coerceIn(
        IslandMetrics.edgeMargin,
        (screenWidth - IslandMetrics.edgeMargin - width).coerceAtLeast(IslandMetrics.edgeMargin),
    )
