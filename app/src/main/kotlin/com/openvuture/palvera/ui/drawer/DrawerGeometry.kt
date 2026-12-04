package com.openvuture.palvera.ui.drawer

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.DrawerSettings
import com.openvuture.palvera.ui.theme.DrawerMetrics
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** Status bar plus the style guide's gap above the drawer; shared with the home gesture layer. */
@Composable
fun rememberDrawerTopGap(): Dp =
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + DrawerMetrics.topGap

data class DrawerGrid(val columns: Int, val rowGap: Dp)

/** Columns and row gap with equal air both ways; the row gap subtracts the name line, floored. */
@Composable
fun rememberDrawerGrid(width: Dp, pitch: Dp, iconSize: Dp): DrawerGrid {
    val labelBand = Palvera.space.xs + with(LocalDensity.current) {
        MaterialTheme.typography.labelMedium.lineHeight.toDp()
    }
    return remember(width, pitch, iconSize, labelBand) { drawerGrid(width, pitch, iconSize, labelBand) }
}

/** The arithmetic behind [rememberDrawerGrid], kept free of Compose for the unit tests. */
fun drawerGrid(width: Dp, pitch: Dp, iconSize: Dp, labelBand: Dp): DrawerGrid {
    // The slack keeps a float rounding error from dropping a column the width really holds.
    val columns = ((width + PITCH_SLACK) / pitch).toInt().coerceAtLeast(1)
    val air = width / columns - iconSize
    return DrawerGrid(columns = columns, rowGap = (air - labelBand).coerceAtLeast(MIN_ROW_GAP))
}

private val PITCH_SLACK = 0.5.dp
private val MIN_ROW_GAP = 4.dp

/** The column counts this device offers: a phone 3 to 6, a tablet 3 to 8. */
@Composable
fun drawerColumnChoices(): IntRange {
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= TABLET_SMALLEST_WIDTH_DP
    return DrawerSettings.MIN_COLUMNS..(if (isTablet) DrawerSettings.MAX_COLUMNS else DrawerSettings.PHONE_MAX_COLUMNS)
}

/** Columns shown in the current window for [uprightColumns]; matches the drawer grid. */
@Composable
fun drawerColumnsHeldNow(uprightColumns: Int): Int {
    val configuration = LocalConfiguration.current
    val pitch = drawerPitchFor(uprightColumns)
    return ((configuration.screenWidthDp.dp - Palvera.space.lg * 2 + PITCH_SLACK) / pitch).toInt().coerceAtLeast(1)
}

/** Cell pitch from the narrow edge for [uprightColumns]; a wider window fits more columns. */
@Composable
fun drawerPitchFor(uprightColumns: Int): Dp {
    val configuration = LocalConfiguration.current
    val narrowEdge = minOf(configuration.screenWidthDp, configuration.screenHeightDp).dp
    return GridMetrics.drawerPitch(narrowEdge - Palvera.space.lg * 2, uprightColumns)
}

private const val TABLET_SMALLEST_WIDTH_DP = 600
