package com.openvuture.palvera.ui.alphabet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import com.openvuture.palvera.launcher.dotKeyOf
import com.openvuture.palvera.ui.components.LocalNotifiedPackages
import com.openvuture.palvera.ui.components.LocalOverlayTurnAlpha
import com.openvuture.palvera.ui.components.notificationDot
import com.openvuture.palvera.ui.components.ReportSheetOpen
import com.openvuture.palvera.ui.components.fadesOnTurn
import com.openvuture.palvera.ui.components.rememberAppIcon
import com.openvuture.palvera.ui.homeInsets
import com.openvuture.palvera.ui.theme.AlphabetMetrics
import com.openvuture.palvera.ui.theme.MenuMetrics
import com.openvuture.palvera.ui.components.SystemBarIconsOnVeil
import com.openvuture.palvera.ui.theme.Palvera
import kotlin.math.abs
import kotlin.math.roundToInt

/** Takes no touches ([alphabetGestures] reads them) and is hidden from accessibility. */
@Composable
fun AlphabetStrip(
    state: AlphabetState,
    alwaysVisible: Boolean,
    appearanceKey: Any,
    modifier: Modifier = Modifier,
) {
    val active = state.touch
    BackHandler(enabled = active != null) { state.close() }
    ReportSheetOpen("alphabet", active != null)
    Box(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics { }
            .onGloballyPositioned { state.screenWidthPx = it.size.width.toFloat() },
    ) {
        if (active != null) {
            SystemBarIconsOnVeil(darkIcons = Palvera.wallpaper.veilIsLight)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Palvera.wallpaper.veil.copy(alpha = Palvera.wallpaper.veilAlpha(MenuMetrics.ALPHABET_SCRIM))),
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(homeInsets)
                .windowInsetsPadding(WindowInsets.systemGestures)
                // With the list open the letters and the list fade aside on a turn, the scrim stays.
                .then(if (active != null) Modifier.fadesOnTurn(LocalOverlayTurnAlpha.current) else Modifier),
        ) {
            val letters = state.shownLetters
            if (letters.isEmpty()) {
                // No strip drawn, so no strip to touch.
                SideEffect { state.stripBounds = null }
                return@BoxWithConstraints
            }
            // Sized as the full alphabet would be: fewer letters make a shorter strip, not taller ones.
            val letterHeight = minOf(
                AlphabetMetrics.letterHeight,
                maxHeight * AlphabetMetrics.STRIP_SHARE / AlphabetIndex.letters.size,
            )
            val stripHeight = letterHeight * letters.size
            val stripTop = (maxHeight - stripHeight) / 2
            // The strip sits in the middle, so the whole height is room centred on it.
            val listRoomPx = with(LocalDensity.current) { maxHeight.toPx() }
            SideEffect { state.listRoomPx = listRoomPx }

            // A held list leaves the letters at rest, hidden unless always shown.
            val sliding = active?.takeIf { !it.isHeld }
            Letters(
                letters = letters,
                active = sliding,
                letterHeight = letterHeight,
                visible = alwaysVisible || sliding != null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = stripTop)
                    .height(stripHeight)
                    .onGloballyPositioned { state.stripBounds = it.boundsInRoot() },
            )
            // Beside the strip, not inside: it would widen the box and pull the strip off the edge.
            if (active != null) {
                val density = LocalDensity.current
                AppsOfLetter(
                    layout = active.layout,
                    width = with(density) { state.listWidthPx(density).toDp() },
                    scrollPx = active.scrollPx,
                    apps = state.appsOf(active.letter),
                    selected = active.selectedApp,
                    iconSize = state.listSize.icon,
                    appearanceKey = appearanceKey,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = -(AlphabetMetrics.stripWidth + AlphabetMetrics.listGap)),
                    top = with(density) { active.layout.topPx.toDp() } + stripTop,
                )
            }
        }
    }
}

@Composable
private fun Letters(letters: List<Char>, active: StripTouch?, letterHeight: Dp, visible: Boolean, modifier: Modifier) {
    Column(modifier = modifier.width(AlphabetMetrics.stripWidth), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!visible) return@Column
        val activeIndex = active?.let { letters.indexOf(it.letter) }
        letters.forEachIndexed { index, letter ->
            val wave = waveOf(activeIndex?.let { abs(it - index) })
            Box(modifier = Modifier.height(letterHeight), contentAlignment = Alignment.Center) {
                Text(
                    text = letter.toString(),
                    // At rest the letters stand on the wallpaper; while touched, on the veil.
                    color = when {
                        wave.isActive -> if (active != null) Palvera.wallpaper.veilAccent else Palvera.wallpaper.accent
                        active != null -> Palvera.wallpaper.onVeil.copy(alpha = wave.alpha)
                        else -> Palvera.wallpaper.onWallpaper.copy(alpha = wave.alpha)
                    },
                    fontSize = wave.size,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    // Unbounded: the swollen letter is taller than its slot and must not be cut.
                    modifier = Modifier
                        .wrapContentHeight(unbounded = true)
                        .offset(x = -wave.lean),
                )
            }
        }
    }
}

/** Long letters shrink rows first, then cut at screen height and scroll via [scrollPx]. */
@Composable
private fun AppsOfLetter(
    layout: ListLayout,
    width: Dp,
    scrollPx: Float,
    apps: List<AlphabetEntry>,
    selected: Int?,
    iconSize: Dp,
    appearanceKey: Any,
    top: Dp,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val row = with(density) { layout.rowPx.toDp() }
    val shown = with(density) { layout.shownPx.toDp() }
    Box(modifier = modifier.offset(y = top).size(width, shown).clipToBounds()) {
        Column(
            modifier = Modifier
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .offset { IntOffset(0, -scrollPx.roundToInt()) },
        ) {
            apps.forEachIndexed { index, app -> AppRow(app, row, iconSize, index == selected, appearanceKey) }
        }
    }
}

@Composable
private fun AppRow(app: AlphabetEntry, height: Dp, iconSize: Dp, selected: Boolean, appearanceKey: Any) {
    val ink = if (selected) Palvera.wallpaper.veilAccent else Palvera.wallpaper.onVeil
    val icon = minOf(iconSize, height - Palvera.space.xs)
    Row(
        modifier = Modifier.height(height).padding(horizontal = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
        // Room for the notification dot beside the icon, also without one, so labels stay in line.
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md + icon * DOT_ROOM_SHARE),
    ) {
        val bitmap = rememberAppIcon(app.componentKey, icon, appearanceKey)
        val notified = dotKeyOf(app.componentKey) in LocalNotifiedPackages.current
        Box(modifier = Modifier.size(icon).notificationDot(Palvera.wallpaper.veilAccent.takeIf { notified }, icon)) {
            bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(icon)) }
        }
        Text(
            text = app.label,
            color = ink,
            fontSize = AlphabetMetrics.appLabel,
            maxLines = 1,
            softWrap = false,
            // A name longer than the screen is wide ends in an ellipsis rather than under the strip.
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class Wave(val size: TextUnit, val lean: Dp, val alpha: Float, val isActive: Boolean)

private fun waveOf(distance: Int?): Wave = when (distance) {
    0 -> Wave(AlphabetMetrics.activeSize, AlphabetMetrics.activeLean, 1f, isActive = true)
    1 -> Wave(AlphabetMetrics.nearSize, AlphabetMetrics.nearLean, 1f, isActive = false)
    2 -> Wave(AlphabetMetrics.nextSize, AlphabetMetrics.nextLean, 1f, isActive = false)
    3 -> Wave(AlphabetMetrics.letterSize, AlphabetMetrics.farLean, AlphabetMetrics.RESTING_ALPHA, isActive = false)
    else -> Wave(AlphabetMetrics.letterSize, Dp.Hairline, AlphabetMetrics.RESTING_ALPHA, isActive = false)
}

private const val DOT_ROOM_SHARE = 0.25f
