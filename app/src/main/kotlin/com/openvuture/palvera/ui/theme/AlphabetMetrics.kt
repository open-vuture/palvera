package com.openvuture.palvera.ui.theme

import androidx.compose.ui.unit.Dp
import com.openvuture.palvera.data.AlphabetIconSize
import com.openvuture.palvera.data.DrawerSpacing
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AlphabetMetrics {
    val letterHeight: Dp = 22.dp
    val stripWidth: Dp = 28.dp
    val letterSize = 12.sp

    /** The Niagara wave: size and lean of the letter under the thumb and its neighbours. */
    val activeSize = 28.sp
    val nearSize = 16.sp
    val nextSize = 13.sp
    val activeLean: Dp = 34.dp
    val nearLean: Dp = 18.dp
    val nextLean: Dp = 8.dp
    val farLean: Dp = 3.dp
    const val RESTING_ALPHA = 0.85f

    /** At most this share of the height, so a phone on its side still fits every letter. */
    const val STRIP_SHARE = 0.9f

    /** Clear of the swollen letter, which leans out by [activeLean]. */
    val listGap: Dp = 64.dp

    /** Free space at the far edge; the list fills the rest so entries start near that edge. */
    val listEdge: Dp = 8.dp

    val appLabel = 18.sp

    /** Small and Tight keep a long letter's list on one screen; larger steps scroll sooner. */
    fun listSize(iconSize: AlphabetIconSize, spacing: DrawerSpacing): AlphabetListSize {
        val icon = when (iconSize) {
            AlphabetIconSize.Small -> 36.dp
            AlphabetIconSize.Medium -> 53.dp
            AlphabetIconSize.Large -> 64.dp
        }
        val gap = when (spacing) {
            DrawerSpacing.Tight -> 16.dp
            DrawerSpacing.Normal -> 24.dp
            DrawerSpacing.Relaxed -> 36.dp
        }
        // A long letter squeezes its rows down to this before the list scrolls.
        return AlphabetListSize(icon = icon, row = icon + gap, minRow = icon + MIN_ROW_GAP)
    }

    private val MIN_ROW_GAP: Dp = 4.dp
}

data class AlphabetListSize(val icon: Dp, val row: Dp, val minRow: Dp)
