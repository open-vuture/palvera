package com.openvuture.palvera.ui.island

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.absoluteValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalViewConfiguration
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.island.IslandContent
import com.openvuture.palvera.launcher.island.IslandState
import com.openvuture.palvera.ui.theme.IslandMetrics
import com.openvuture.palvera.ui.theme.Motion
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.Radius

/** Black like a phone's own island; a line runs round its edge when something arrives, never when it opens. */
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
    /** Over another app or under the status bar: at rest it keeps to the camera as a ring. */
    discreet: Boolean = false,
    /** The camera double tap is bound: a tap on the camera waits a moment for a second one. */
    cameraDoubleTap: Boolean = false,
) {
    if (state == IslandState.Hidden) return
    // Null while resting: an empty capsule has no row, no panel and nothing a tap could open.
    val event = state.current

    val size = when (state) {
        is IslandState.Expanded -> CapsuleSize.Expanded
        else -> if (discreet) CapsuleSize.Ring else CapsuleSize.Idle
    }

    // Only the player needs the tall panel; others would float in a box four times their size.
    val contentHeight = if (event?.content is IslandContent.Media) {
        IslandMetrics.expandedMediaHeight
    } else {
        IslandMetrics.expandedTextHeight
    }
    val panelHeight = contentHeight + if (state.pageCount > 1) IslandMetrics.pageDotsHeight else 0.dp

    val target = capsuleBounds(size, cutout, screenWidth, statusBarHeight, panelHeight, placement)
    val collapsed = capsuleBounds(
        CapsuleSize.Idle,
        cutout,
        screenWidth,
        statusBarHeight,
        placement = placement,
    )
    val collapsedHeight = collapsed.height

    // The camera's own line, not the capsule's middle: the capsule's top is clamped to the screen edge.
    val cameraLine = (cutout?.centerY ?: (statusBarHeight / 2)) + placement.offsetY
    // The ring can be taller than a capsule the user made very thin; it still sits on the camera.
    val ringHeight = capsuleBounds(CapsuleSize.Ring, cutout, screenWidth, statusBarHeight, placement = placement).height
    val centredUpTo = maxOf(collapsedHeight, ringHeight)

    // Up to the capsule's height everything is centred on the camera; a panel grows down from the capsule's top.
    fun topFor(boxHeight: Dp): Dp =
        if (boxHeight > centredUpTo) expandedMargin(collapsed.top) else (cameraLine - boxHeight / 2).coerceAtLeast(0.dp)

    // The window as the system has really sized it; it lags the request by frames, so growing waits for it.
    var actualWindow by remember { mutableStateOf<DpSize?>(null) }
    val room = actualWindow
    // Bounded by the window as applied, which is rounded to whole pixels and may be a hair under the target.
    val widthGoal = room?.let { minOf(target.width, it.width) } ?: target.width
    val heightGoal = room?.let { minOf(target.height, it.height) } ?: target.height
    val width by animateDpAsState(widthGoal, Motion.entering(), label = "islandWidth")
    val height by animateDpAsState(heightGoal, Motion.entering(), label = "islandHeight")
    val corner by animateDpAsState(
        // A stadium while collapsed (a circle as a ring), the style guide's large radius once it is a panel.
        if (size == CapsuleSize.Expanded) Radius.island else target.height / 2,
        Motion.entering(),
        label = "islandCorner",
    )

    val density = LocalDensity.current
    val centerX = (cutout?.centerX ?: (screenWidth / 2)) + placement.offsetX

    // Opened, it spans the screen with the top gap at the sides too; the clamp keeps that gap while it grows.
    val sideMargin = if (size == CapsuleSize.Expanded) expandedMargin(collapsed.top) else IslandMetrics.edgeMargin
    val left = leftEdgeFor(centerX, width, screenWidth, sideMargin)

    // The camera is not the capsule's middle once the capsule is pushed back on screen.
    val gapStart = (centerX - (cutout?.width ?: 0.dp) / 2 - left).coerceAtLeast(0.dp)

    // The window jumps to the larger size and keeps it until the motion ends: moved every frame, it lagged and the capsule lurched.
    val currentTarget by rememberUpdatedState(target)
    var windowSize by remember { mutableStateOf(DpSize(target.width, target.height)) }
    // Opened, the window covers the screen so an outside tap closes the panel; closing drops it straight back.
    val coversScreen = size == CapsuleSize.Expanded
    LaunchedEffect(Unit) {
        snapshotFlow { Triple(width, height, currentTarget) }.collect { (currentWidth, currentHeight, goal) ->
            val settled = currentWidth == goal.width && currentHeight == goal.height
            windowSize = if (settled) {
                DpSize(goal.width, goal.height)
            } else {
                DpSize(maxOf(windowSize.width, currentWidth, goal.width), maxOf(windowSize.height, currentHeight, goal.height))
            }
        }
    }
    // Keyed on what it reads, or rotation goes stale.
    LaunchedEffect(coversScreen, windowSize, centerX, screenWidth, density, collapsed.top, cameraLine, centredUpTo) {
        if (coversScreen) {
            onBounds(WindowBounds.FULL_SCREEN)
            return@LaunchedEffect
        }
        onBounds(
            with(density) {
                WindowBounds(
                    width = windowSize.width.roundToPx(),
                    height = windowSize.height.roundToPx(),
                    x = (leftEdgeFor(centerX, windowSize.width, screenWidth) + windowSize.width / 2 - screenWidth / 2).roundToPx(),
                    y = topFor(windowSize.height).roundToPx(),
                )
            },
        )
    }

    val swipe = rememberIslandSwipe()
    val tapScope = rememberCoroutineScope()
    val doubleTapWindow = LocalViewConfiguration.current.doubleTapTimeoutMillis
    var waitingSingleTap by remember { mutableStateOf<Job?>(null) }
    // A waiting single tap is read when it fires, and dropped once what it would act on has changed.
    val latestEvent by rememberUpdatedState(event)
    val latestSize by rememberUpdatedState(size)
    LaunchedEffect(event?.key, size) { waitingSingleTap?.cancel() }

    IslandTheme {
        // Decided once per fresh arrival: a late recomposition turning it null would freeze a running line.
        val arrivedAt = state.lastArrival
        val freshArrival = remember(arrivedAt) {
            arrivedAt.takeIf { it > 0L && android.os.SystemClock.elapsedRealtime() - it < FRESH_ARRIVAL_MS }
        }
        val arrivalSweep = rememberIslandSweep(freshArrival, laps = 1.5f)
        // Opening stops an arrival's line still running: an opened island carries no effect.
        LaunchedEffect(size == CapsuleSize.Expanded) { if (size == CapsuleSize.Expanded) arrivalSweep.finish() }
        val sweepColor = MaterialTheme.colorScheme.primary
        val panelAlpha by animateFloatAsState(
            if (size == CapsuleSize.Expanded) 1f else 0f,
            tween(Motion.QUICK_MS, delayMillis = if (size == CapsuleSize.Expanded) Motion.SHEET_MS / 2 else 0),
            label = "islandPanel",
        )

        // Placed against the window as it is now; only the full-screen or the unmeasured window is this wide.
        val atOrigin = room == null || room.width > screenWidth - IslandMetrics.edgeMargin
        val windowLeft = if (atOrigin) 0.dp else leftEdgeFor(centerX, room.width, screenWidth)
        val windowTop = if (atOrigin) 0.dp else topFor(room.height)
        // Within a dp of the target: the window rounds to whole pixels and nudges the goal after landing.
        val shrunk = size == CapsuleSize.Ring &&
            (width - target.width).value.absoluteValue < 1f &&
            (height - target.height).value.absoluteValue < 1f
        val ringAlpha by animateFloatAsState(
            if (shrunk) 1f else 0f,
            if (shrunk) tween(Motion.QUICK_MS) else snap(),
            label = "islandRing",
        )
        // Leaves as the shrinking starts, or its glyphs ride the closing edge into the camera.
        val rowAlpha by animateFloatAsState(
            if (size == CapsuleSize.Ring || size == CapsuleSize.Expanded) 0f else 1f,
            tween(Motion.QUICK_MS),
            label = "islandRow",
        )

        // A Box, not Modifier.height: a fixed-size window's ComposeView forces min height to full window.
        Box(
            modifier
                .fillMaxSize()
                .onSizeChanged { actualWindow = with(density) { DpSize(it.width.toDp(), it.height.toDp()) } },
        ) {
            // Under the capsule, so only touches that miss it land here; siblings do not share a touch.
            if (coversScreen) {
                OutsideCatcher(onTouch = actions.onDismiss)
            }

            Column(
                Modifier
                    .offset { IntOffset((left - windowLeft).roundToPx(), (topFor(height) - windowTop).roundToPx()) }
                    // After the offset, or the touch area stays unshifted; one loop, as two pointerInputs fight.
                    .islandTouch(
                        swipe = swipe,
                        swipeKey = event?.key?.takeIf { size == CapsuleSize.Expanded },
                        onTap = { at ->
                            fun single() {
                                val now = latestEvent ?: return
                                if (latestSize == CapsuleSize.Expanded) actions.onOpen(now) else actions.onToggle()
                            }
                            // The camera's spot, at least a finger wide; the ring is nothing but that spot.
                            val half = maxOf(cutout?.width ?: 0.dp, GridMetrics.minimumTouchTarget) / 2
                            val cameraMiddle = gapStart + (cutout?.width ?: 0.dp) / 2
                            val onCamera = size == CapsuleSize.Ring ||
                                with(density) { (at.x.toDp() - cameraMiddle).value.absoluteValue <= half.value }
                            val pending = waitingSingleTap?.takeIf { it.isActive }
                            waitingSingleTap = null
                            pending?.cancel()
                            when {
                                // Two quick taps on the camera: the gesture, and no open or close on top of it.
                                pending != null && onCamera -> actions.onCameraDoubleTap()
                                !cameraDoubleTap || size == CapsuleSize.Expanded || !onCamera -> single()
                                else -> waitingSingleTap = tapScope.launch {
                                    delay(doubleTapWindow)
                                    single()
                                }
                            }
                        },
                        onSwipeAway = actions.onSwipeAway,
                        canTurn = state.pageCount > 1,
                        onTurn = { step ->
                            // A turn is no tap: a camera tap waiting for its second must not open the panel after it.
                            waitingSingleTap?.cancel()
                            waitingSingleTap = null
                            actions.onTurnPage(step)
                        },
                    )
                    .width(width)
                    // Drawn height; the rest of the window is transparent reach below the system strip.
                    .height(height)
                    // Before the background and border, so the whole panel moves and not only its text.
                    .islandSwipeLayer(swipe)
                    // Clipped, so the panel's text never stands outside the capsule while it grows.
                    .clip(RoundedCornerShape(corner))
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(corner))
                    .islandSweep(arrivalSweep, sweepColor, { corner })
                    .islandRing({ ringAlpha }, sweepColor),
            ) {
                CollapsedRow(
                    state = state,
                    gapStart = gapStart,
                    gapWidth = cutout?.width ?: 0.dp,
                    height = collapsedHeight,
                    expanded = size == CapsuleSize.Expanded,
                    // Held on the camera's line while the capsule is shorter than its row, and gone as a ring.
                    modifier = Modifier
                        .offset { IntOffset(0, -((collapsedHeight - minOf(height, collapsedHeight)) / 2).roundToPx()) }
                        .graphicsLayer { alpha = rowAlpha },
                )

                if (size == CapsuleSize.Expanded && event != null) {
                    IslandPanel(
                        event = event,
                        actions = actions,
                        modifier = Modifier
                            .graphicsLayer { alpha = panelAlpha }
                            .padding(
                                start = Palvera.space.lg,
                                end = Palvera.space.lg,
                                bottom = Palvera.space.lg,
                            ),
                    )
                    if (state.pageCount > 1) {
                        PageDots(
                            page = state.pageIndex,
                            pages = state.pageCount,
                            modifier = Modifier.graphicsLayer { alpha = panelAlpha },
                        )
                    }
                }
            }
        }
    }
}

/** The rest of the full-screen window while opened: the first touch closes the panel and goes no further. */
@Composable
private fun OutsideCatcher(onTouch: () -> Unit) {
    val touch by rememberUpdatedState(onTouch)
    val label = stringResource(R.string.island_close)
    Box(
        Modifier
            .fillMaxSize()
            // TalkBack lands on this window too; without an action it could neither close it nor reach the app.
            .semantics { onClick(label = label) { touch(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    touch()
                }
            },
    )
}

/** Text left of the camera, indicator right: the middle has no room around a punch hole. */
@Composable
private fun CollapsedRow(
    state: IslandState,
    gapStart: Dp,
    gapWidth: Dp,
    height: Dp,
    expanded: Boolean,
    modifier: Modifier = Modifier,
) {
    val event = state.current ?: return

    // A camera near the edge leaves no room left of it; then everything goes right of the hole.
    val leftRoom = gapStart - Palvera.space.md - Palvera.space.sm
    val fitsLeft = leftRoom >= IslandMetrics.glyph

    Row(modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically) {
        if (fitsLeft) {
            Row(
                Modifier.width(gapStart).padding(start = Palvera.space.md, end = Palvera.space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IslandLeading(event, IslandMetrics.glyph)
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

            IslandTrailing(event = event)
        }
    }
}

/** Shared by layout and window bounds; a pixel's disagreement misaligns the hole. */
private fun leftEdgeFor(centerX: Dp, width: Dp, screenWidth: Dp, margin: Dp = IslandMetrics.edgeMargin): Dp =
    (centerX - width / 2).coerceIn(
        margin,
        (screenWidth - margin - width).coerceAtLeast(margin),
    )

private const val FRESH_ARRIVAL_MS = 1_500L
