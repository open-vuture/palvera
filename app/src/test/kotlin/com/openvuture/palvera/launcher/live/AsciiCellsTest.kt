package com.openvuture.palvera.launcher.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AsciiCellsTest {

    @Test
    fun `levels run coarse to fine and cover the surface`() {
        val levels = AsciiGrid.levels(1080, 2400, fineCell = 16.0)
        assertEquals(AsciiGrid.STEPS, levels.size)
        assertEquals(AsciiLevel(16, 29, 68, 83), levels.last())
        assertTrue(levels.zipWithNext().all { (coarse, fine) -> coarse.cellWidth > fine.cellWidth })
        assertTrue(levels.all { it.columns * it.cellWidth >= 1080 && it.rows * it.cellHeight >= 2400 })
    }

    @Test
    fun `a small texture limit caps the coarse cells only`() {
        val levels = AsciiGrid.levels(1080, 2400, fineCell = 16.0, maxCellWidth = 4096 / AsciiGrid.GLYPHS.length)
        assertTrue(levels.all { it.cellWidth * AsciiGrid.GLYPHS.length <= 4096 })
        assertEquals(16, levels.last().cellWidth)
    }

    @Test
    fun `the sheet holds three blocks of rows per level`() {
        val levels = AsciiGrid.levels(120, 200, fineCell = 6.0)
        val sheet = AsciiCells.sheet(gradient(120, 200), 120, 200, levels)
        assertEquals(levels.maxOf { it.columns }, sheet.width)
        assertEquals(levels.sumOf { 3 * it.rows }, sheet.height)
    }

    @Test
    fun `black stays empty and light cells get a glyph in their colour`() {
        val width = 120
        val height = 200
        // Left half black, right half orange.
        val pixels = IntArray(width * height) { if (it % width < width / 2) BLACK else ORANGE }
        val levels = AsciiGrid.levels(width, height, fineCell = 6.0)
        val sheet = AsciiCells.sheet(pixels, width, height, levels)
        val fine = levels.last()
        val top = levels.dropLast(1).sumOf { 3 * it.rows }
        val glyphRow = top + fine.rows + fine.rows / 2
        assertEquals(0, red(sheet.argb[glyphRow * sheet.width]))
        val rightGlyph = red(sheet.argb[glyphRow * sheet.width + fine.columns - 1])
        assertTrue("glyph $rightGlyph", rightGlyph in 1 until AsciiGrid.GLYPHS.length)
        val colour = sheet.argb[(top + fine.rows / 2) * sheet.width + fine.columns - 1]
        assertTrue("orange keeps more red than blue", red(colour) > (colour and 0xFF))
    }

    @Test
    fun `the settle order is an even rank with the subject first`() {
        val width = 120
        val height = 200
        val levels = AsciiGrid.levels(width, height, fineCell = 6.0)
        val subject = FloatArray(width * height) { if (it % width < 30 && it / width < 50) 1f else 0f }
        val sheet = AsciiCells.sheet(gradient(width, height), width, height, levels, subject, width, height)
        val fine = levels.last()
        val top = levels.dropLast(1).sumOf { 3 * it.rows } + fine.rows
        val orders = (0 until fine.rows).flatMap { row -> (0 until fine.columns).map { (sheet.argb[(top + row) * sheet.width + it] shr 8) and 0xFF } }
        assertEquals(0, orders.min())
        assertEquals(255, orders.max())
        assertTrue("the subject's corner settles early", orders[0] < 64)
        assertTrue("the far corner settles late", orders.last() > 192)
    }

    private fun gradient(width: Int, height: Int) = IntArray(width * height) { i ->
        val v = (i % width) * 255 / width
        BLACK or (v shl 16) or ((i / width * 255 / height) shl 8) or 0x40
    }

    private fun red(argb: Int) = (argb shr 16) and 0xFF

    private companion object {
        const val BLACK = -0x1000000
        const val ORANGE = -0x009a00
    }
}
