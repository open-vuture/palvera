package com.openvuture.palvera.ui.alphabet

import org.junit.Assert.assertEquals
import org.junit.Test

class AlphabetIndexTest {

    @Test
    fun `accents fold into their letter and everything else is other`() {
        assertEquals('A', AlphabetIndex.letterOf("Ärzte"))
        assertEquals('O', AlphabetIndex.letterOf("österreich"))
        assertEquals('S', AlphabetIndex.letterOf("  Signal"))
        assertEquals(AlphabetIndex.OTHER, AlphabetIndex.letterOf("1Password"))
        assertEquals(AlphabetIndex.OTHER, AlphabetIndex.letterOf("日本"))
        assertEquals(AlphabetIndex.OTHER, AlphabetIndex.letterOf(""))
    }

    @Test
    fun `a position on the strip maps to a letter and stays inside it`() {
        assertEquals('A', AlphabetIndex.letterAt(-0.2f))
        assertEquals('A', AlphabetIndex.letterAt(0f))
        assertEquals(AlphabetIndex.OTHER, AlphabetIndex.letterAt(1f))
        assertEquals('N', AlphabetIndex.letterAt(13.5f / AlphabetIndex.letters.size))
    }

    @Test
    fun `only letters with apps are shown, and the strip maps onto them alone`() {
        val groups = AlphabetIndex.group(listOf("Maps", "Camera", "1Password")) { it }
        val shown = AlphabetIndex.lettersWithApps(groups)
        assertEquals(listOf('C', 'M', AlphabetIndex.OTHER), shown)
        assertEquals('C', AlphabetIndex.letterAt(0.1f, shown))
        assertEquals('M', AlphabetIndex.letterAt(0.5f, shown))
        assertEquals(AlphabetIndex.OTHER, AlphabetIndex.letterAt(0.9f, shown))
        assertEquals(null, AlphabetIndex.letterAt(0.5f, emptyList()))
    }

    @Test
    fun `groups are sorted without regard to case`() {
        val groups = AlphabetIndex.group(listOf("spotify", "Signal", "Steam", "Maps")) { it }
        assertEquals(listOf("Signal", "spotify", "Steam"), groups['S'])
        assertEquals(listOf("Maps"), groups['M'])
    }
}
