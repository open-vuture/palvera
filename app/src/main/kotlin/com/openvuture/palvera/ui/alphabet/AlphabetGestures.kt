package com.openvuture.palvera.ui.alphabet

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import com.openvuture.palvera.ui.components.LocalFeedback
import com.openvuture.palvera.data.AlphabetIconSize
import com.openvuture.palvera.data.DrawerSpacing
import com.openvuture.palvera.ui.theme.AlphabetListSize
import com.openvuture.palvera.ui.theme.AlphabetMetrics
import kotlin.math.abs

/** isHeld once the thumb lifted; scrollPx is the scroll of a list taller than the screen. */
data class StripTouch(
    val letter: Char,
    val layout: ListLayout,
    val selectedApp: Int?,
    val isHeld: Boolean = false,
    val scrollPx: Float = 0f,
)

@Stable
class AlphabetState {
    var touch by mutableStateOf<StripTouch?>(null)
        internal set

    /** Where the letters are, in root coordinates. Written by layout, read by the gesture. */
    internal var stripBounds: Rect? = null
    internal var groups: Map<Char, List<AlphabetEntry>> = emptyMap()
        set(value) {
            field = value
            val letters = AlphabetIndex.lettersWithApps(value)
            if (letters != shownLetters) shownLetters = letters
        }

    /** The strip's letters: only those with apps. State, so the strip redraws when an app comes or goes. */
    var shownLetters by mutableStateOf(emptyList<Char>())
        private set

    /** The width of the whole screen in pixels, where the list ends. Written by layout. */
    internal var screenWidthPx: Float = 0f

    /** The height a letter's list may take, centred on the strip, in pixels. Written by layout. */
    internal var listRoomPx: Float = 0f

    /** Strip on the left edge, list to its right. Written from the setting, read by the gesture. */
    internal var leftHanded: Boolean = false

    /** Written from the settings; the gesture lays rows out with it and the strip draws them with it. */
    var listSize by mutableStateOf(AlphabetMetrics.listSize(AlphabetIconSize.Medium, DrawerSpacing.Normal))
        internal set

    /** How far [x] lies from the strip, towards the side its list opens on. Negative is past the edge. */
    internal fun awayFromStrip(x: Float, strip: Rect): Float = if (leftHanded) x - strip.right else strip.left - x

    /** Ignores the far edge's gesture inset. */
    internal fun listWidthPx(density: Density): Float = with(density) {
        val strip = stripBounds ?: return 0f
        val stripSide = if (leftHanded) screenWidthPx - strip.right else strip.left
        val room = stripSide - AlphabetMetrics.listGap.toPx() - AlphabetMetrics.listEdge.toPx()
        room.coerceAtLeast(0f)
    }

    fun appsOf(letter: Char): List<AlphabetEntry> = groups[letter].orEmpty()

    internal fun follow(point: Offset, density: Density): Boolean = with(density) {
        val strip = stripBounds ?: return false
        val inList = awayFromStrip(point.x, strip) > AlphabetMetrics.listGap.toPx() / 2
        val held = touch
        // Left of the strip the thumb is choosing an app, and the letter holds.
        val letter = if (inList && held != null) {
            held.letter
        } else {
            AlphabetIndex.letterAt((point.y - strip.top) / strip.height, shownLetters) ?: return false
        }
        val layout = layoutFor(letter, strip, density)
        val changedLetter = held?.letter != letter
        val scroll = if (changedLetter || held == null) 0f else held.scrollPx
        val selected = if (inList) appIndexIn(layout, scroll, point, strip, density) else null
        touch = StripTouch(letter, layout, selected, scrollPx = scroll)
        changedLetter
    }

    /** The app of the open letter under [point], or null; for a tap on the list left open. */
    internal fun appAt(point: Offset, density: Density): AlphabetEntry? {
        val strip = stripBounds ?: return null
        val open = touch ?: return null
        val index = appIndexIn(open.layout, open.scrollPx, point, strip, density) ?: return null
        return appsOf(open.letter).getOrNull(index)
    }

    /** The letters go back to rest; the list is what is left to use. */
    internal fun hold() {
        touch = touch?.copy(selectedApp = null, isHeld = true)
    }

    fun close() {
        touch = null
    }

    private fun layoutFor(letter: Char, strip: Rect, density: Density): ListLayout = with(density) {
        ListLayout.of(
            count = appsOf(letter).size,
            stripPx = strip.height,
            roomPx = listRoomPx,
            rowPx = listSize.row.toPx(),
            minRowPx = listSize.minRow.toPx(),
        )
    }

    /** Scrolls a held list longer than the screen by [deltaPx], a finger's travel upwards. */
    internal fun scrollBy(deltaPx: Float) {
        val open = touch?.takeIf { it.isHeld } ?: return
        touch = open.copy(scrollPx = (open.scrollPx + deltaPx).coerceIn(0f, open.layout.maxScrollPx))
    }

    private fun appIndexIn(layout: ListLayout, scrollPx: Float, point: Offset, strip: Rect, density: Density): Int? =
        with(density) {
            val fromList = awayFromStrip(point.x, strip) - AlphabetMetrics.listGap.toPx()
            layout.indexAt(fromList, point.y - strip.top - layout.topPx, listWidthPx(density), scrollPx)
        }
}

/** Consumes only past touch slop, so taps reach widgets and the home loop sees no swipe. */
@Composable
fun Modifier.alphabetGestures(
    state: AlphabetState,
    entries: List<AlphabetEntry>,
    leftHanded: Boolean,
    listSize: AlphabetListSize,
    onLaunch: (String) -> Unit,
): Modifier {
    state.leftHanded = leftHanded
    SideEffect { if (state.listSize != listSize) state.listSize = listSize }
    val feedback = LocalFeedback.current
    val launch by rememberUpdatedState(onLaunch)
    val groups = remember(entries) { AlphabetIndex.group(entries) { it.label } }
    // After composition: the strip's letters are state, and are not written while composing.
    SideEffect { state.groups = groups }
    // An app change shifts the list under its layout, so a tap would hit a neighbour: close it.
    LaunchedEffect(entries) { state.close() }
    var origin by remember { mutableStateOf(Offset.Zero) }

    return onGloballyPositioned { origin = it.positionInRoot() }.pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val strip = state.stripBounds ?: return@awaitEachGesture
            val start = down.position + origin
            val reach = AlphabetMetrics.stripWidth.toPx() / 2
            val onStrip = state.awayFromStrip(start.x, strip) <= reach && start.y in strip.top..strip.bottom
            val wasOpen = state.touch != null
            if (!wasOpen && !onStrip) return@awaitEachGesture

            // An open list owns the screen: nothing under it may react to this touch.
            if (wasOpen) down.consume()
            // Back on the strip with the list open, the letter follows the thumb at once.
            var sliding = wasOpen && onStrip
            if (sliding) state.follow(start, this@pointerInput)
            var last = start
            var lifted = false
            // With the list open, a slide that starts beside the strip is not a tap on an app.
            var strayed = false
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if (sliding || wasOpen) change.consume()
                    if (!change.pressed) {
                        lifted = true
                        break
                    }
                    val previous = last
                    last = change.position + origin
                    if (!sliding && (last - start).getDistance() > viewConfiguration.touchSlop) strayed = true
                    if (!sliding) {
                        // A held list longer than the screen scrolls under a finger dragging it.
                        if (wasOpen && !onStrip && strayed) state.scrollBy(previous.y - last.y)
                        if (!onStrip || abs(last.y - start.y) < viewConfiguration.touchSlop) continue
                        sliding = true
                        change.consume()
                    }
                    if (state.follow(last, this@pointerInput)) feedback.tick()
                }
            } finally {
                // A lost pointer is not a choice: close rather than leave the screen darkened.
                if (!lifted) state.close()
            }
            if (!lifted) return@awaitEachGesture

            val picked = when {
                sliding -> state.touch?.let { touch -> touch.selectedApp?.let { state.appsOf(touch.letter).getOrNull(it) } }
                strayed -> null
                else -> state.appAt(last, this@pointerInput)
            }
            when {
                picked != null -> {
                    state.close()
                    launch(picked.componentKey)
                }
                sliding -> state.hold()
                // A tap on empty space while the list was open.
                else -> state.close()
            }
        }
    }
}

data class AlphabetEntry(val componentKey: String, val label: String)
