package com.openvuture.palvera.ui.wallpaper

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.ui.menu.MenuIcons
import com.openvuture.palvera.ui.theme.Palvera
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Composes only cards near the top; positions are read in layer and draw, so spins skip recomposition. */
@Composable
fun DeckCards(
    entries: List<WallpaperEntry>,
    pictures: Map<String, ImageBitmap>,
    /** The top card's video file, when the top card is a live wallpaper; only that one plays. */
    topVideo: TopVideo?,
    motion: DeckMotion,
    pulse: () -> Float,
    layout: DeckLayout,
    modifier: Modifier,
) {
    // The jolt pushes the top card away from the pivot, toward the screen's middle.
    val awayFromPivot = if (layout.mirrored) 1f else -1f
    val joltX = if (layout.horizontal) 0f else awayFromPivot * JOLT_DP
    val joltY = if (layout.horizontal) awayFromPivot * JOLT_DP else 0f
    val card = layout.card
    val reach = DeckGeometry.SEATS + DeckGeometry.FADE_CARDS
    val inReach by remember(entries.size) {
        derivedStateOf {
            val position = motion.position.value
            (ceil(position - reach).toInt().coerceAtLeast(0))..(floor(position + reach).toInt().coerceAtMost(entries.size))
        }
    }
    // Stacking order changes only when another card comes to the top, so it follows the detent.
    val top by remember { derivedStateOf { motion.nearest } }
    val scrim = Palvera.wallpaper.scrim
    val shape = MaterialTheme.shapes.small
    Box(modifier = modifier.fillMaxSize()) {
        for (index in inReach) {
            key(index) {
                val place = { DeckGeometry.place(index, motion.position.value, layout) }
                Box(
                    modifier = Modifier
                        .zIndex(Z_TOP - abs(index - top) * Z_PER_CARD)
                        .graphicsLayer {
                            val at = place()
                            val jolt = if (at.depth < TOP_DEPTH) pulse() else 0f
                            translationX = (at.centerX - card.width / 2f + joltX * jolt).dp.toPx()
                            translationY = (at.centerY - card.height / 2f + joltY * jolt).dp.toPx()
                            rotationZ = at.rotation
                            scaleX = at.scale * (1f + JOLT_SCALE * jolt)
                            scaleY = scaleX
                            alpha = at.alpha
                            shadowElevation = (if (at.depth < TOP_DEPTH) TOP_SHADOW else CARD_SHADOW).toPx()
                            this.shape = shape
                            clip = true
                        }
                        .size(card.width.dp, card.height.dp),
                ) {
                    val entry = entries.getOrNull(index)
                    if (entry == null) AddCard() else PictureCard(pictures[entry.id])
                    if (index == top && entry != null && topVideo?.entryId == entry.id) {
                        key(topVideo.file) { DeckVideo(topVideo.file, Modifier.fillMaxSize()) }
                    }
                    // Deeper in the hand is darker; a plain veil, so the picture keeps its colours.
                    Box(modifier = Modifier.fillMaxSize().drawBehind { drawRect(scrim.copy(alpha = place().shade)) })
                }
            }
        }
    }
}

data class TopVideo(val entryId: String, val file: File)

@Composable
private fun PictureCard(picture: ImageBitmap?) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        if (picture != null) {
            Image(picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun AddCard() {
    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
        verticalArrangement = Arrangement.spacedBy(Palvera.space.sm, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(MenuIcons.Plus, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(40.dp))
        Text(stringResource(R.string.wallpaper_add_pictures), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** One pointer loop for the deck: drag riffles, fling spins, strict tap picks, cross swipe switches. */
fun Modifier.deckGestures(
    motion: DeckMotion,
    scope: CoroutineScope,
    layout: DeckLayout,
    cardCount: State<Int>,
    onTap: State<(index: Int) -> Unit>,
    onSwitch: State<() -> Unit>,
): Modifier = pointerInput(motion, layout) {
    val pxPerCard = layout.pxPerCard.dp.toPx()
    val scrollSlop = viewConfiguration.touchSlop * SCROLL_SLOP_FACTOR
    var running: Job? = null
    awaitEachGesture {
        val down = awaitFirstDown()
        // A touch on a still-turning deck only stops it; one during the final ease is a normal tap.
        val position = motion.position.value
        val caughtMoving = (running?.isActive == true || motion.position.isRunning) &&
            abs(position - position.roundToInt()) > NEARLY_SETTLED
        running?.cancel()
        scope.launch { motion.position.stop() }
        val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
        var startPosition = motion.position.value
        var scrolling = false
        var switching = false
        var liftedCleanly = false
        var heldMs = Long.MAX_VALUE
        var strayed = false
        var raw = startPosition
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                liftedCleanly = !change.isConsumed
                heldMs = change.uptimeMillis - down.uptimeMillis
                break
            }
            tracker.addPosition(change.uptimeMillis, change.position)
            // Measured from the landing point, not summed along the way: a trembling tap stays a tap.
            val dy = change.position.y - down.position.y
            val dx = change.position.x - down.position.x
            // Along the wheel turns it; across the wheel switches Static and Live.
            val along = if (layout.horizontal) dx else dy
            val across = if (layout.horizontal) dy else dx
            if (abs(dx) > viewConfiguration.touchSlop || abs(dy) > viewConfiguration.touchSlop) strayed = true
            if (!scrolling && abs(across) > scrollSlop * SWITCH_SLOP_FACTOR && abs(across) > abs(along) * SWITCH_DOMINANCE) {
                switching = true
                change.consume()
            }
            if (!scrolling && !switching && abs(along) > scrollSlop && abs(along) > abs(across)) {
                scrolling = true
                // Read now, after the stop has landed, so the first move does not jump back.
                startPosition = motion.position.value + along / pxPerCard
            }
            if (scrolling) {
                change.consume()
                raw = motion.clamp(startPosition - along / pxPerCard)
                scope.launch { motion.follow(raw) }
            }
        }
        if (switching) {
            // A cancelled touch arrives as a lift already consumed: only a real one switches.
            if (liftedCleanly) onSwitch.value()
            if (!motion.position.isRunning) running = scope.launch { motion.glideTo(motion.position.value.roundToInt()) }
            return@awaitEachGesture
        }
        if (!scrolling) {
            val quick = heldMs < viewConfiguration.longPressTimeoutMillis
            if (liftedCleanly && !strayed && quick && !caughtMoving) {
                val finger = down.position
                cardAt(finger.x.toDp().value, finger.y.toDp().value, motion.position.value, layout, cardCount.value)
                    ?.let { onTap.value(it) }
            } else if (!motion.position.isRunning) {
                running = scope.launch { motion.glideTo(motion.position.value.roundToInt()) }
            }
            return@awaitEachGesture
        }
        // Pixels per second up (or left) become cards per millisecond forward.
        val fling = tracker.calculateVelocity()
        val velocity = -(if (layout.horizontal) fling.x else fling.y) / pxPerCard / MS_PER_SECOND
        running = scope.launch {
            if (abs(velocity) > FLING_SPEED) motion.spin(raw, velocity) else motion.glideTo(raw.roundToInt())
        }
    }
}

/** The card under the finger by its real drawn outline, front to back; null on empty ground. */
internal fun cardAt(
    fingerX: Float,
    fingerY: Float,
    position: Float,
    layout: DeckLayout,
    cardCount: Int,
): Int? {
    val reach = (DeckGeometry.SEATS + DeckGeometry.FADE_CARDS).toInt() + 1
    val nearest = position.roundToInt()
    return ((nearest - reach)..(nearest + reach))
        .filter { it in 0 until cardCount }
        // Front first: the same order the cards are stacked in.
        .sortedBy { abs(it - position) }
        .firstOrNull { index ->
            val at = DeckGeometry.place(index, position, layout)
            at.alpha > 0f && at.contains(fingerX, fingerY, layout.card)
        }
}

/** Whether a point lies on this card, its rotation and scale included. */
private fun CardPlacement.contains(x: Float, y: Float, card: CardSize): Boolean {
    val radians = Math.toRadians(-rotation.toDouble())
    val dx = x - centerX
    val dy = y - centerY
    val localX = (dx * cos(radians) - dy * sin(radians)).toFloat()
    val localY = (dx * sin(radians) + dy * cos(radians)).toFloat()
    return abs(localX) <= card.width * scale / 2f && abs(localY) <= card.height * scale / 2f
}

internal fun CoroutineScope.launchGlide(motion: DeckMotion, index: Int) {
    launch { motion.glideTo(index) }
}

private const val TOP_DEPTH = 0.5f
private const val Z_TOP = 100f
private const val Z_PER_CARD = 10f
private val TOP_SHADOW = 14.dp
private val CARD_SHADOW = 6.dp

/** The detent's jolt on the top card: a few dp toward the middle and a breath larger. */
private const val JOLT_DP = 5f
private const val JOLT_SCALE = 0.03f
private const val MS_PER_SECOND = 1000f

/** How far from a picture a turning deck still takes a tap, in cards. */
private const val NEARLY_SETTLED = 0.25f

/** A swipe across the wheel travels this many scroll slops, mostly across, before it switches wheels. */
private const val SWITCH_SLOP_FACTOR = 3f
private const val SWITCH_DOMINANCE = 1.5f

/** How many touch slops a finger must move up or down before a touch counts as a scroll. */
private const val SCROLL_SLOP_FACTOR = 2f
