package com.openvuture.palvera.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A tablet gains columns, it does not enlarge icons. */
class GridMetricsTest {

    /** Phone portrait, tablet landscape, and the sizes in between. */
    private val widths = listOf(360.dp, 411.dp, 600.dp, 800.dp, 1280.dp, 1600.dp)

    @Test
    fun `cell size never changes with the available width`() {
        // The cell must never depend on screen size, or a tablet becomes a zoomed phone.
        assertEquals(72.dp, GridMetrics.cell)
        assertEquals(48.dp, GridMetrics.icon)
    }

    @Test
    fun `a wider screen yields more columns, never fewer`() {
        val counts = widths.map { GridMetrics.columnsIn(it, edgeInset = 16.dp) }
        assertEquals(counts.sortedBy { it }, counts)
        assertTrue("expected growth across $widths, got $counts", counts.last() > counts.first())
    }

    @Test
    fun `a phone fits four to six columns`() {
        val columns = GridMetrics.columnsIn(411.dp, edgeInset = EdgeInset.compact)
        assertTrue("got $columns", columns in 4..6)
    }

    @Test
    fun `a tablet fits noticeably more`() {
        val tablet = GridMetrics.columnsIn(1280.dp, edgeInset = EdgeInset.expanded)
        val phone = GridMetrics.columnsIn(411.dp, edgeInset = EdgeInset.compact)
        assertTrue("tablet $tablet should exceed phone $phone", tablet > phone)
    }

    @Test
    fun `a window narrower than one cell still reports one column`() {
        // Zero columns would make the grid undrawable and firstFreeCell loop over nothing.
        assertEquals(1, GridMetrics.columnsIn(20.dp, edgeInset = 16.dp))
        assertEquals(1, GridMetrics.rowsIn(0.dp))
    }

    @Test
    fun `the edge inset costs columns rather than shrinking them`() {
        val tight = GridMetrics.columnsIn(600.dp, edgeInset = 0.dp)
        val padded = GridMetrics.columnsIn(600.dp, edgeInset = 64.dp)
        assertTrue("$padded should be at most $tight", padded <= tight)
    }
}
