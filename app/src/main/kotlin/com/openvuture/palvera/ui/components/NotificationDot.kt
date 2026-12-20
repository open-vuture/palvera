package com.openvuture.palvera.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/** Dot keys of apps with a notification now; empty while the dots are off or not allowed. */
val LocalNotifiedPackages = compositionLocalOf<Set<String>> { emptySet() }

/** A dot beside the top end of an icon of [iconSize] that is centred at the top of this box. */
fun Modifier.notificationDot(color: Color?, iconSize: Dp): Modifier {
    if (color == null) return this
    return drawWithContent {
        drawContent()
        val icon = iconSize.toPx()
        val radius = icon * DOT_RADIUS_SHARE
        val iconEnd = (size.width + icon) / 2
        drawCircle(color, radius = radius, center = Offset(iconEnd + icon * GAP_SHARE + radius, radius))
    }
}

/** Of the icon's side; small enough to fit the air beside a drawer icon at Tight spacing. */
private const val DOT_RADIUS_SHARE = 0.1f
private const val GAP_SHARE = 0.04f
