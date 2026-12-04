package com.openvuture.palvera.ui.wallpaper

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperKind
import com.openvuture.palvera.ui.components.LocalFeedback
import com.openvuture.palvera.ui.homeInsets
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.MenuMetrics
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.colourOrderOf
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** What the deck reads and does, so it takes one parameter for the outside world. */
class DeckActions(
    /** A stored picture at most this long on its long side. Not for the main thread. */
    val loadPicture: suspend (id: String, longestEdge: Int) -> Bitmap?,
    val nameOf: suspend (id: String) -> String?,
    /** A live wallpaper's video file, or null when it is missing. Not for the main thread. */
    val videoFile: suspend (id: String) -> File?,
    /** Puts the picture up wherever settings say the picker sets (home, or home and lock). */
    val onSet: (id: String) -> Unit,
    val onAdd: () -> Unit,
    val onClose: () -> Unit,
)

/** Deck of cards on a wheel; see docs/style-guide.md for the approved behaviour. */
@Composable
fun WallpaperDeck(
    entries: List<WallpaperEntry>,
    onWallId: String?,
    actions: DeckActions,
) {
    // Opens on the wheel of what is up now: Live for a video wallpaper, Static otherwise.
    var kind by rememberSaveable {
        mutableStateOf(entries.firstOrNull { it.id == onWallId }?.kind ?: WallpaperKind.Static)
    }
    val shown = remember(entries, kind) {
        entries.filter { it.kind == kind }
            .sortedBy { entry -> entry.tone?.let(::colourOrderOf) ?: UNMEASURED }
    }
    val toggle = { kind = if (kind == WallpaperKind.Static) WallpaperKind.Live else WallpaperKind.Static }
    Box(modifier = Modifier.fillMaxSize()) {
        key(kind) {
            Deck(shown, onWallId, mirrored = kind == WallpaperKind.Live, onSwitch = toggle, actions = actions)
        }
        // No close button: the home gesture and back close the deck.
        KindWords(kind, onSelect = { kind = it })
    }
}

@Composable
private fun Deck(entries: List<WallpaperEntry>, onWallId: String?, mirrored: Boolean, onSwitch: () -> Unit, actions: DeckActions) {
    val switchKind = rememberUpdatedState(onSwitch)
    val cardCount = entries.size + 1
    val currentCountState = rememberUpdatedState(cardCount)
    val currentCount by currentCountState
    val motion = remember {
        DeckMotion(initial = entries.indexOfFirst { it.id == onWallId }.coerceAtLeast(0).toFloat()) { currentCount }
    }
    val pictures = rememberDeckPictures(entries, motion, actions)
    val feedback = LocalFeedback.current
    val pulse = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val nearest by remember { derivedStateOf { motion.nearest } }

    // Click before the jolt: waiting for the jolt dropped clicks in a fast spin.
    LaunchedEffect(motion) {
        snapshotFlow { motion.nearest }.distinctUntilChanged().drop(1).collect {
            feedback.detent()
            launch {
                pulse.snapTo(1f)
                pulse.animateTo(0f, tween(DeckMetrics.PULSE_MS))
            }
        }
    }

    // Pictures removed while the deck is open: it must not stand past the last card.
    LaunchedEffect(cardCount) {
        if (motion.position.value > cardCount - 1) motion.glideTo(cardCount - 1)
    }

    // The top picture stays on top when the order changes under an open deck.
    val topId = remember { mutableStateOf(entries.getOrNull(nearest)?.id) }
    LaunchedEffect(nearest) { entries.getOrNull(nearest)?.let { topId.value = it.id } }
    LaunchedEffect(entries) {
        val index = entries.indexOfFirst { it.id == topId.value }
        if (index >= 0 && index != motion.nearest) motion.position.snapTo(index.toFloat())
    }

    val onCardTap = rememberUpdatedState<(Int) -> Unit> { tapped ->
        // The top card sets even while the deck eases the last bit into it.
        if (tapped != motion.nearest) {
            scope.launchGlide(motion, tapped)
        } else {
            val entry = entries.getOrNull(tapped)
            if (entry == null) {
                actions.onAdd()
            } else {
                actions.onClose()
                actions.onSet(entry.id)
            }
        }
    }

    val focused = entries.getOrNull(nearest)
    // Tagged with its card id; opened only once the deck stands still, so a slow drag never builds a player per card.
    var topVideo by remember { mutableStateOf<TopVideo?>(null) }
    LaunchedEffect(focused?.id, entries) {
        topVideo = null
        val video = focused?.takeIf { it.isVideo } ?: return@LaunchedEffect
        do {
            val before = motion.position.value
            delay(DeckMetrics.VIDEO_SETTLE_MS)
        } while (motion.position.value != before)
        topVideo = actions.videoFile(video.id)?.let { TopVideo(video.id, it) }
    }
    val groundPicture = rememberGroundPicture(motion) {
        val top = entries.getOrNull(motion.nearest)
        when {
            entries.isEmpty() -> GroundSource.Clear
            top == null -> GroundSource.Keep
            top.id in pictures.failed -> GroundSource.Clear
            else -> pictures.bitmaps[top.id]?.let { GroundSource.Picture(it) } ?: GroundSource.Keep
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Palvera.wallpaper.scrim)) {
        DeckGround(groundPicture)

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layout = remember(maxWidth, maxHeight, mirrored) { DeckLayout(maxWidth.value, maxHeight.value, mirrored) }
            val addPictures = stringResource(R.string.wallpaper_add_pictures)
            val positionName = stringResource(R.string.wallpaper_deck_position, nearest + 1, entries.size)
            val setAsWallpaper = stringResource(R.string.wallpaper_deck_set)
            val previousPicture = stringResource(R.string.wallpaper_deck_previous)
            val nextPicture = stringResource(R.string.wallpaper_deck_next)
            val otherSide = stringResource(if (mirrored) R.string.wallpaper_deck_static else R.string.wallpaper_deck_live)
            DeckCards(
                entries = entries,
                pictures = pictures.bitmaps,
                topVideo = topVideo,
                motion = motion,
                pulse = { pulse.value },
                layout = layout,
                modifier = Modifier
                    .deckGestures(motion, scope, layout, currentCountState, onCardTap, switchKind)
                    // The pointer loop carries no semantics: a screen reader steps and sets by actions.
                    .semantics {
                        contentDescription = focused?.let { pictures.names[it.id] ?: positionName }
                            ?: addPictures
                        onClick(label = if (focused == null) addPictures else setAsWallpaper) {
                            onCardTap.value(nearest)
                            true
                        }
                        customActions = listOf(
                            CustomAccessibilityAction(previousPicture) { scope.launchGlide(motion, nearest - 1); true },
                            CustomAccessibilityAction(nextPicture) { scope.launchGlide(motion, nearest + 1); true },
                            CustomAccessibilityAction(otherSide) { switchKind.value(); true },
                        )
                    },
            )
        }

    }
}

/** Chosen word in full ink, the other faded; each keeps a full touch target. */
@Composable
private fun KindWords(kind: WallpaperKind, onSelect: (WallpaperKind) -> Unit) {
    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(homeInsets)) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = Palvera.space.xl, bottom = Palvera.space.xxl)
                .height(MenuMetrics.button),
            horizontalArrangement = Arrangement.spacedBy(Palvera.space.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (option in WallpaperKind.entries) {
                val chosen = option == kind
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = GridMetrics.minimumTouchTarget, minHeight = GridMetrics.minimumTouchTarget)
                        .clickable(role = Role.Tab, onClick = { onSelect(option) })
                        .semantics { selected = chosen },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(if (option == WallpaperKind.Live) R.string.wallpaper_kind_live else R.string.wallpaper_kind_static),
                        // The corner menu's label: same face and size as the words beside the button there.
                        style = MaterialTheme.typography.bodyLarge,
                        fontSize = MenuMetrics.labelSize,
                        fontWeight = if (chosen) FontWeight.Medium else FontWeight.Normal,
                        color = if (chosen) Palvera.wallpaper.onWallpaper else Palvera.wallpaper.onGroundMuted,
                    )
                }
            }
        }
    }
}

/** The top card's picture, full screen, darkened and softened, crossfading when it changes. */
@Composable
private fun DeckGround(picture: ImageBitmap?) {
    Crossfade(targetState = picture, animationSpec = tween(DeckMetrics.CROSSFADE_MS), label = "deckGround") { shown ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (shown != null) {
                Image(
                    bitmap = shown,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(DeckMetrics.groundBlur),
                )
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(Palvera.wallpaper.scrim.copy(alpha = DeckMetrics.VEIL)))
}

/** What the ground should show for the card on top. */
private sealed interface GroundSource {
    class Picture(val bitmap: ImageBitmap) : GroundSource

    /** Still loading, or the Add card: the ground keeps what it shows. */
    data object Keep : GroundSource

    /** Nothing to show: a picture that failed, or no pictures left. */
    data object Clear : GroundSource
}

/** The top picture once the deck stands still, so a spin does not crossfade through every card. */
@Composable
private fun rememberGroundPicture(motion: DeckMotion, source: () -> GroundSource): ImageBitmap? {
    var ground by remember { mutableStateOf<ImageBitmap?>(null) }
    val currentSource = rememberUpdatedState(source)
    LaunchedEffect(motion) {
        val opened = motion.position.value
        // Combined, so a picture arriving after the deck stopped still reaches the ground.
        snapshotFlow { motion.position.value to currentSource.value() }.collectLatest { (position, top) ->
            // The first picture of a deck that has not moved goes up at once; any other waits.
            if (!(ground == null && position == opened)) delay(DeckMetrics.GROUND_SETTLE_MS)
            when (top) {
                is GroundSource.Picture -> ground = top.bitmap
                GroundSource.Clear -> ground = null
                GroundSource.Keep -> Unit
            }
        }
    }
    return ground
}

/** The pictures near the top card and their names (read out by a screen reader), loaded as the deck turns. */
private class DeckPictures {
    val bitmaps = mutableStateMapOf<String, ImageBitmap>()
    val names = mutableStateMapOf<String, String>()

    /** Unreadable pictures, not asked for again while the deck is open. */
    val failed = mutableStateMapOf<String, Unit>()

    /** Kept across changes of the list: a decode cancelled by one may still run on beside the next. */
    val decoding = Semaphore(DeckMetrics.PARALLEL_LOADS)
}

@Composable
private fun rememberDeckPictures(entries: List<WallpaperEntry>, motion: DeckMotion, actions: DeckActions): DeckPictures {
    val pictures = remember { DeckPictures() }
    val longestEdge = DeckMetrics.PICTURE_EDGE_PX
    LaunchedEffect(entries) {
        fun wantedAround(nearest: Int): List<String> = entries.indices
            .filter { abs(it - nearest) <= DeckMetrics.LOADED_AROUND }
            .sortedBy { abs(it - nearest) }
            .map { entries[it].id }

        // The top card as last handled here, so every check below agrees with the last eviction.
        val centre = MutableStateFlow(motion.nearest)
        val loading = mutableSetOf<String>()
        launch {
            snapshotFlow { motion.nearest }.distinctUntilChanged().collect { nearest ->
                val wanted = wantedAround(nearest)
                // Far cards give their memory back: forty pictures would not fit.
                pictures.bitmaps.keys.filter { it !in wanted }.forEach { pictures.bitmaps.remove(it) }
                centre.value = nearest
            }
        }
        // Workers rather than a load per card: each takes the missing picture nearest the top card
        // now, and a load once started runs to the end. Cancelled at every card, a fast spin
        // finished none and riffled through empty plates.
        repeat(DeckMetrics.PARALLEL_LOADS) {
            launch {
                while (true) {
                    val at = centre.value
                    val id = wantedAround(at).firstOrNull { it !in pictures.bitmaps && it !in loading && it !in pictures.failed }
                    if (id == null) {
                        centre.first { it != at }
                        continue
                    }
                    loading += id
                    try {
                        val bitmap = pictures.decoding.withPermit { actions.loadPicture(id, longestEdge) }
                        if (bitmap == null) {
                            pictures.failed[id] = Unit
                            continue
                        }
                        // Uploaded to the GPU now, not in the frame that first draws the card.
                        bitmap.prepareToDraw()
                        if (id in wantedAround(centre.value)) {
                            pictures.bitmaps[id] = bitmap.asImageBitmap()
                            actions.nameOf(id)?.let { pictures.names[id] = it }
                        }
                    } finally {
                        loading -= id
                    }
                }
            }
        }
    }
    return pictures
}

/** Where a picture whose colour is not measured yet stands: after every measured one. */
private const val UNMEASURED = 10f


