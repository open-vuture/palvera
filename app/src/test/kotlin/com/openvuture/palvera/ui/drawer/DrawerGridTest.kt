package com.openvuture.palvera.ui.drawer

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.DrawerSpacing
import org.junit.Assert.assertEquals
import org.junit.Test

/** The air between drawer icons is the same across and down, whatever the count and spacing. */
class DrawerGridTest {

    // A 411dp phone less the drawer's 16dp edges, and labelMedium's 16sp line plus 4dp above it.
    private val phoneWidth = 379.dp
    private val labelBand = 20.dp

    private fun airDown(grid: DrawerGrid): Dp = labelBand + grid.rowGap

    @Test
    fun airIsEqualAcrossAndDownOnAPhone() {
        for (columns in 3..7) {
            for (spacing in DrawerSpacing.entries) {
                val pitch = phoneWidth / columns
                val icon = pitch * spacing.iconShare
                val grid = drawerGrid(phoneWidth, pitch, icon, labelBand)
                val airAcross = (pitch - icon).value

                assertEquals("columns", columns, grid.columns)
                if (airAcross - labelBand.value >= 4f) {
                    assertEquals("$columns columns, $spacing", airAcross, airDown(grid).value, 0.01f)
                } else {
                    // Too dense for a name's line: the floor holds and the rows run looser.
                    assertEquals("$columns columns, $spacing", 4f, grid.rowGap.value, 0.01f)
                }
            }
        }
    }

    @Test
    fun aDenseGridKeepsRoomForTheName() {
        val pitch = phoneWidth / 7
        val grid = drawerGrid(phoneWidth, pitch, pitch * DrawerSpacing.Tight.iconShare, labelBand)

        assertEquals(4f, grid.rowGap.value, 0.01f)
    }

    @Test
    fun largerTextKeepsTheAirEqualWhereItFitsAndFloorsWhereNot() {
        val pitch = phoneWidth / 5
        val largeTextBand = 4.dp + 16.dp * 1.3f
        val normal = drawerGrid(phoneWidth, pitch, pitch * DrawerSpacing.Normal.iconShare, largeTextBand)
        val tight = drawerGrid(phoneWidth, pitch, pitch * DrawerSpacing.Tight.iconShare, largeTextBand)

        assertEquals((pitch * (1 - DrawerSpacing.Normal.iconShare)).value, (largeTextBand + normal.rowGap).value, 0.01f)
        assertEquals(4f, tight.rowGap.value, 0.01f)
    }

    @Test
    fun aWiderWindowTakesMoreColumnsAndKeepsTheAirEqual() {
        val pitch = phoneWidth / 5
        val icon = pitch * DrawerSpacing.Normal.iconShare
        val landscape = 900.dp
        val grid = drawerGrid(landscape, pitch, icon, labelBand)

        assertEquals(11, grid.columns)
        assertEquals((landscape / 11 - icon).value, airDown(grid).value, 0.01f)
    }

    @Test
    fun spacingStepsAreClearlyApart() {
        val pitch = phoneWidth / 5
        val air = DrawerSpacing.entries.map { (pitch * (1 - it.iconShare)).value }

        // Tight, Normal, Relaxed: at least 6dp between neighbouring steps on the default grid.
        assertEquals(true, air.zipWithNext().all { (a, b) -> b - a >= 6f })
    }
}
