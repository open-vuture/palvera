package com.openvuture.palvera.launcher.svg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LucideCatalogTest {
    private val house = LucideIcon("house", listOf("home", "living"), "<path d=\"M3 10 L12 3 L21 10\" />")
    private val homeAlarm = LucideIcon("alarm-clock", listOf("morning"), "<circle cx=\"12\" cy=\"13\" r=\"8\" />")
    private val homeCar = LucideIcon("house-plus", listOf("home", "add"), "<path d=\"M12 8v6\" />")

    @Test
    fun `a line splits into name, terms and markup`() {
        val icon = LucideCatalog.parseLine("a-arrow-down\tletter,font size\t<path d=\"m14 12 4 4\" />")
        assertEquals("a-arrow-down", icon?.name)
        assertEquals(listOf("letter", "font size"), icon?.terms)
        assertNull(LucideCatalog.parseLine("broken line"))
    }

    @Test
    fun `a name hit ranks before a term hit`() {
        val found = LucideCatalog.search(listOf(homeCar, house, homeAlarm), "house")
        assertEquals(listOf("house", "house-plus"), found.map { it.name })
        assertEquals(listOf("house", "house-plus"), LucideCatalog.search(listOf(homeAlarm, house, homeCar), "home").map { it.name })
    }

    @Test
    fun `every bundled icon parses as a glyph`() {
        val tsv = File("src/main/assets/lucide/icons.tsv")
        val icons = tsv.readLines().mapNotNull(LucideCatalog::parseLine)
        assertTrue(icons.size > 2000)
        val broken = icons.filter { runCatching { parseSvgGlyph(it.toSvg()) }.isFailure }.map { it.name }
        assertEquals(emptyList<String>(), broken)
    }
}
