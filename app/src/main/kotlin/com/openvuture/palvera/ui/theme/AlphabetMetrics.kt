package com.openvuture.palvera.ui.theme

import androidx.compose.ui.unit.Dp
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

    /** A 28sp label read as oversized next to the rest of the launcher. */
    val appRow: Dp = 52.dp

    /** The smallest a row may get before a long letter spills into a second column. */
    val minAppRow: Dp = 40.dp
    val appIcon: Dp = 36.dp
    val appLabel = 18.sp
}
