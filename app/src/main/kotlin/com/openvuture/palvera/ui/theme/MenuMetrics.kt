package com.openvuture.palvera.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object MenuMetrics {
    /** The corner button, closed and open alike: it never moves. */
    val button: Dp = 56.dp

    val rowHeight: Dp = 52.dp
    val rowGap: Dp = 8.dp
    val labelSize = 20.sp
    val rowIcon: Dp = 24.dp

    /** An app in the menu: no label, the icon is the name. */
    val appIcon: Dp = 56.dp

    /** Also the gap above the button; 12dp read as icons stuck together. */
    val appRowGap: Dp = 20.dp

    /** Column spread cap on wide windows; on a phone five columns share the width (~24dp gaps). */
    val maxAppGap: Dp = 40.dp

    /** Between the apps and the functions above them: twice the app row gap, so they read as two groups. */
    val sectionGap: Dp = 40.dp

    const val SCRIM_BLURRED = 0.7f
    const val SCRIM_UNBLURRED = 0.85f

    /** Behind the alphabet while a thumb is on it. */
    const val ALPHABET_SCRIM = 0.8f

    /** The widgets' own blur at full open, quantised like the window's. */
    val contentBlur: Dp = 16.dp
    const val BLUR_STEPS = 8
}
