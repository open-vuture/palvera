package com.openvuture.palvera.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing scale from docs/style-guide.md: seven 8dp steps, nothing in between. */
@Immutable
data class Spacing(
    /** Icon to its label. */
    val xs: Dp = 4.dp,
    /** Inside a chip, between list rows. */
    val sm: Dp = 8.dp,
    /** Card padding, compact. */
    val md: Dp = 12.dp,
    /** Card padding standard; screen edge on Compact. */
    val lg: Dp = 16.dp,
    /** Between sections; screen edge on Medium. */
    val xl: Dp = 24.dp,
    /** Between major blocks; screen edge on Expanded. */
    val xxl: Dp = 32.dp,
    /** Minimum touch target, and the band reserved above the search field. */
    val xxxl: Dp = 48.dp,
)

val LocalSpacing = staticCompositionLocalOf { Spacing() }

/** Radii as numbers: the island animates its corner, and shapes cannot interpolate. */
object Radius {
    /** One radius for every surface and control. */
    val extraSmall: Dp = 4.dp
    val small: Dp = 4.dp
    val medium: Dp = 4.dp
    val large: Dp = 4.dp

    /** Hugs a round camera, so it keeps its own curve instead of 4dp. */
    val island: Dp = 28.dp
}

val PalveraShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.extraSmall),
    small = RoundedCornerShape(Radius.small),
    medium = RoundedCornerShape(Radius.medium),
    large = RoundedCornerShape(Radius.large),
    extraLarge = RoundedCornerShape(Radius.large),
)

object GridMetrics {
    /** Fixed so icons keep their physical size; tablets gain columns instead. */
    val cell: Dp = 72.dp

    val gutter: Dp = 8.dp

    /** Nothing smaller than this may be tapped, invisible hit area included. */
    val minimumTouchTarget: Dp = 48.dp

    /** Visible control height; the tap area stays minimumTouchTarget. */
    val controlHeight: Dp = 36.dp

    val icon: Dp = 48.dp

    /** Derived, not configured, which keeps icon size constant across devices. */
    fun columnsIn(availableWidth: Dp, edgeInset: Dp, cell: Dp = this.cell): Int =
        fit(availableWidth - edgeInset * 2, cell)

    /** Same derivation vertically. The last partial row is not drawn. */
    fun rowsIn(availableHeight: Dp, edgeInset: Dp = 0.dp, cell: Dp = this.cell): Int =
        fit(availableHeight - edgeInset * 2, cell)

    /** The user picks the count; size follows and the air lives inside the column. */
    fun drawerPitch(width: Dp, columns: Int): Dp = width / columns

    /** The icon in a cell of any size, in the proportion of the style guide's 48dp in 72dp. */
    fun iconIn(cell: Dp): Dp = cell * (icon / this.cell)

    private fun fit(available: Dp, cell: Dp): Int {
        val usable = available + gutter
        val perCell = cell + gutter
        return (usable / perCell).toInt().coerceAtLeast(1)
    }
}

/** Line weights. One width everywhere, per the style guide. */
object Stroke {
    val border: Dp = 1.dp

    /** Marks the one thing that is selected. Thick enough to read at a thumbnail's size. */
    val focus: Dp = 2.dp
}

object Elevation {
    /** An icon held by the finger. High enough to read as picked up, not as floating away. */
    val dragged: Dp = 12.dp
}

object OverlayMetrics {
    /** Taller lists cover the home screen and collide with the keyboard. */
    val maxListHeight: Dp = 420.dp

    /** The loading indicator, sized to read as one icon rather than a dialog. */
    val loadingIndicator: Dp = 48.dp
}

object GestureMetrics {
    /** Starts where the system back-gesture inset ends, so the two never overlap. */
    val edgeBand: Dp = 56.dp

    val edgeSwipeTravel: Dp = 120.dp

    /** A thumb's reach into a corner; larger squares would take plain swipes up and down near the edges. */
    val cornerSquare: Dp = 80.dp

    /** Enough travel for the angle to mean something; the touch slop alone is a few pixels of jitter. */
    val cornerDecideTravel: Dp = 24.dp

    /** px/s; low because a flick is how anyone opens a drawer. */
    const val FLING_VELOCITY = 400f

    /** How far a drag with no flick behind it has to get before it counts as the gesture. */
    const val COMMIT_FRACTION = 0.3f

    /** Wide: the reachable part of the target is beside the cutout, not on it. */
    val cutoutTouchMargin: Dp = 32.dp

    /** The cutout itself cannot be tapped, so this band is the whole reachable target. */
    val cutoutTouchReach: Dp = 72.dp

    /** Longer than double-tap: the finger must travel back to the edge between swipes. */
    const val DOUBLE_SWIPE_WINDOW_MS = 450L

    /** About the button's size, so a wobbly tap is still a tap. */
    val buttonSwipeTravel: Dp = 40.dp

    /** The top share of the home screen a swipe down may not start in; it belongs to the system. */
    const val SWIPE_DOWN_TOP_FRACTION = 0.2f

    /** The bottom share a swipe up may not start in; gesture navigation's swipe home lives there. */
    const val SWIPE_UP_BOTTOM_FRACTION = 0.1f

    /** A double tap and drag this long runs a slider through its whole range. */
    val holdDragRange: Dp = 240.dp

    /** A second press held this long is a hold: longer than a tap's press, well under a long press. */
    const val HOLD_ARM_MS = 180L
}

/** Overlay windows get touches on the cutout, so the capsule is sized to the hole. */
object IslandMetrics {

    /** A fixed decision: camera hole sizes disagree across sources. A Pixel's 29dp hole plus the 3.5dp running line on both sides, and air. */
    val collapsedHeight: Dp = 46.dp


    /** Over other apps the resting island is only this accent ring round the camera, thin on purpose. */
    val ringStroke: Dp = 1.5.dp

    /** Black between the camera and the ring, so the ring reads as round the hole and not on it. */
    val ringGap: Dp = 1.dp

    /** The ring's hole where the screen has no camera cutout. */
    val ringFallbackHole: Dp = 12.dp

    /** Room for a 16dp glyph or "100%" plus padding; 48dp clipped "100%" to "10..." (2026-12-19). */
    val flank: Dp = 56.dp

    /** What the capsule is when there is no cutout to hug: a plain pill, centred. */
    val minimumWidth: Dp = 96.dp

    /** Without a minimum aspect a tall-status-bar capsule is a blob. */
    const val MINIMUM_ASPECT = 2.2f

    /** Kept clear of the screen's own edges, so the capsule never bleeds off the side. */
    val edgeMargin: Dp = 12.dp

    /** The opened panel's least gap to the screen's sides and top, for a camera that sits at the very edge. */
    val expandedMinMargin: Dp = 4.dp

    /** Only the player needs this height; other panels stay compact. */
    val expandedMediaHeight: Dp = 148.dp

    /** Everything else: a line, a second line under it, and the air around them. */
    val expandedTextHeight: Dp = 72.dp

    /** Room under the panel for the page dots, when there is more than one page. */
    val pageDotsHeight: Dp = 24.dp

    val pageDot: Dp = 6.dp

    /** The artwork or glyph inside the resting capsule, either side of the camera. */
    val glyph: Dp = 16.dp

    val expandedArtwork: Dp = 56.dp

    /** The player's keys: smaller than a home widget's, they sit in a panel under the camera. */
    val playerButton: Dp = 40.dp
}

object DrawerMetrics {
    /** Without it the drawer reads as a second app rather than a panel over home. */
    val topGap: Dp = 36.dp

    /** Between the search field and the first row of icons. */
    val gridTopPadding: Dp = 24.dp

    val handleWidth: Dp = 32.dp
    val handleHeight: Dp = 4.dp

    /** At half, the panel moves at twice finger speed and a normal swipe opens it. */
    const val DRAG_TRAVEL_FRACTION = 0.5f

    /** Where a released drag settles to, as a share of the travel. */
    const val SETTLE_FRACTION = 0.3f

    /** Strong enough that only colours remain; past 150 the platform blur adds nothing. */
    const val BLUR_RADIUS_PX = 150

    /** Each blur change relayouts the window; eight steps look smooth. */
    const val BLUR_STEPS = 8

    /** Lower and the wallpaper through the panel makes the grid unreadable. */
    const val PANEL_ALPHA = 0.94f
}

/** Screen edge inset per window size class, from the style guide's layout table. */
object EdgeInset {
    val compact: Dp = 16.dp
    val medium: Dp = 24.dp
    val expanded: Dp = 32.dp
}
