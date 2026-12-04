package com.openvuture.palvera.ui.menu

import org.junit.Assert.assertEquals
import org.junit.Test

class AppPlacementTest {

    private fun cells(count: Int, columns: Int = 5) =
        AppPlacement(count, columns).let { placement -> (0 until count).map(placement::cellOf) }

    @Test
    fun `the first apps sit beside the button and run outward`() {
        val placement = AppPlacement(3)
        assertEquals(0, placement.rowsAbove)
        // Column 4 is the button's.
        assertEquals(listOf(3, 2, 1), cells(3).map { it.column })
        assertEquals(setOf(0), cells(3).map { it.rowFromBottom }.toSet())
    }

    @Test
    fun `the row above fills from the far edge back towards the button`() {
        val cells = cells(9)
        assertEquals(1, AppPlacement(9).rowsAbove)
        assertEquals((3 downTo 0).map { AppPlacement.Cell(it, 0) }, cells.take(4))
        assertEquals((0..4).map { AppPlacement.Cell(it, 1) }, cells.drop(4))
    }

    @Test
    fun `the third row turns again and starts at the button's side`() {
        val cells = cells(11)
        assertEquals(2, AppPlacement(11).rowsAbove)
        assertEquals(listOf(AppPlacement.Cell(4, 2), AppPlacement.Cell(3, 2)), cells.takeLast(2))
    }

    @Test
    fun `adding an app moves none of the others`() {
        val before = cells(7)
        assertEquals(before, cells(8).take(7))
    }

    @Test
    fun `a wide window fills beside the button first`() {
        // Twelve columns, six apps: columns 10 down to 5, the button in 11.
        assertEquals((10 downTo 5).map { AppPlacement.Cell(it, 0) }, cells(6, columns = 12))
    }
}
