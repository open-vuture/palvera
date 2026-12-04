package com.openvuture.palvera.ui.wallpaper

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The deck around its cards, from the approved mockup; the cards themselves are [DeckGeometry]. */
object DeckMetrics {
    /** Darker than 66 % so the cards behind the top one recede. */
    const val VEIL = 0.78f
    val groundBlur: Dp = 5.dp
    const val CROSSFADE_MS = 360

    /** The detent's jolt of the top card. */
    const val PULSE_MS = 150

    /** Pictures held in memory either side of the top card: the visible ones and one more. */
    const val LOADED_AROUND = 5

    /** Two decodes at once: one keeps a spin waiting, more starve the frames of the CPU. */
    const val PARALLEL_LOADS = 2

    /** How long the deck stands still before the ground under it changes picture. */
    const val GROUND_SETTLE_MS = 150L

    /** Nearly sharp on a ~1550 px card; eleven of these (~40 MB) are the ceiling. */
    const val PICTURE_EDGE_PX = 1400

    /** How long the deck stands still on a video card before it plays: long enough to skip a spin's passing cards. */
    const val VIDEO_SETTLE_MS = 250L
}
