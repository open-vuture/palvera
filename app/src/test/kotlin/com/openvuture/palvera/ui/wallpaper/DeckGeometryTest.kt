package com.openvuture.palvera.ui.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckGeometryTest {

    private val upright = DeckLayout(screenWidth = 412f, screenHeight = 915f)
    private val sideways = DeckLayout(screenWidth = 915f, screenHeight = 412f)

    @Test
    fun `the top card stands in the middle of the screen, clearly larger, upright`() {
        val top = DeckGeometry.place(index = 4, position = 4f, layout = upright)
        assertEquals(upright.topX, top.centerX, 0.01f)
        assertEquals(upright.topY, top.centerY, 0.01f)
        assertEquals(1.55f, top.scale, 0.0001f)
        assertEquals(0f, top.rotation, 0.0001f)
        assertEquals(0f, top.shade, 0.0001f)
    }

    @Test
    fun `neighbours fan in even steps, mirrored above and below`() {
        val above = DeckGeometry.place(3, 4f, upright)
        val below = DeckGeometry.place(5, 4f, upright)
        assertEquals(DeckGeometry.STEP_DEGREES, above.rotation, 0.0001f)
        assertEquals(-DeckGeometry.STEP_DEGREES, below.rotation, 0.0001f)
        assertEquals(upright.topY - above.centerY, below.centerY - upright.topY, 0.01f)
        assertEquals(1f, below.scale, 0.0001f)
        assertTrue(below.centerX > upright.topX)
    }

    @Test
    fun `three cards a side show fully, the fourth faintly, the fifth not at all`() {
        assertEquals(1f, DeckGeometry.place(7, 4f, upright).alpha, 0.0001f)
        val fourth = DeckGeometry.place(8, 4f, upright).alpha
        assertTrue(fourth in 0.1f..0.3f)
        assertEquals(0f, DeckGeometry.place(9, 4f, upright).alpha, 0.0001f)
    }

    @Test
    fun `the cards behind are well dark from the first one on, deeper ones darker, capped`() {
        assertEquals(0.46f, DeckGeometry.shadeAt(1f), 0.0001f)
        assertEquals(0.58f, DeckGeometry.shadeAt(2f), 0.0001f)
        assertEquals(0.8f, DeckGeometry.shadeAt(4f), 0.0001f)
        assertEquals(0.8f, DeckGeometry.shadeAt(6f), 0.0001f)
        // No jump while a card turns from the top into the hand.
        assertEquals(DeckGeometry.shadeAt(0.999f), DeckGeometry.shadeAt(1f), 0.001f)
    }

    @Test
    fun `the ratchet holds every picture and passes a fast spin through`() {
        assertEquals(3f, DeckGeometry.ratchet(3f, weight = 1f), 0.0001f)
        assertEquals(3.4f, DeckGeometry.ratchet(3.4f, weight = 0f), 0.0001f)
        // Near a picture the deck sticks: a fifth of the way moves it far less than a fifth.
        assertTrue(DeckGeometry.ratchet(3.2f, weight = 1f) - 3f < 0.1f)
        assertEquals(3.5f, DeckGeometry.ratchet(3.5f, weight = 1f), 0.0001f)
    }

    @Test
    fun `the live wheel is the static one held in the other hand`() {
        val left = upright.copy(mirrored = true)
        for (index in 0..4) {
            val right = DeckGeometry.place(index, position = 1.3f, layout = upright)
            val mirrored = DeckGeometry.place(index, position = 1.3f, layout = left)

            assertEquals(upright.screenWidth - right.centerX, mirrored.centerX, 0.01f)
            assertEquals(right.centerY, mirrored.centerY, 0.01f)
            assertEquals(-right.rotation, mirrored.rotation, 0.01f)
        }
    }

    @Test
    fun `upright the deck keeps the approved portrait card`() {
        assertFalse(upright.horizontal)
        assertEquals(DeckGeometry.portraitCard, upright.card)
    }

    @Test
    fun `on its side the cards are shaped like the screen and the top one takes its share of the width`() {
        val card = sideways.card

        assertTrue(sideways.horizontal)
        assertEquals(915f / 412f, card.width / card.height, 0.001f)
        assertEquals(915f * DeckGeometry.LANDSCAPE_TOP_SHARE, card.width * (1f + sideways.lift), 0.01f)
        // Upright the top card is about 0.6-0.7 of the long side: sideways it matches.
        val uprightShare = upright.card.height * (1f + upright.lift) / upright.screenHeight
        assertEquals(uprightShare, DeckGeometry.LANDSCAPE_TOP_SHARE, 0.1f)
    }

    @Test
    fun `on its side the wheel turns sideways, around a pivot below, above for live`() {
        val top = DeckGeometry.place(4, 4f, sideways)
        val right = DeckGeometry.place(5, 4f, sideways)
        val left = DeckGeometry.place(3, 4f, sideways)
        assertEquals(sideways.topX, top.centerX, 0.01f)
        assertEquals(sideways.topY, top.centerY, 0.01f)
        assertTrue(right.centerX > top.centerX && left.centerX < top.centerX)
        // Static: the arc bows up, its sides fall away below the top card, leaning outward.
        assertTrue(right.centerY > top.centerY)
        assertEquals(DeckGeometry.STEP_DEGREES, right.rotation, 0.0001f)

        val live = DeckGeometry.place(5, 4f, sideways.copy(mirrored = true))
        assertEquals(right.centerX, live.centerX, 0.01f)
        assertEquals(sideways.topY - (right.centerY - sideways.topY), live.centerY, 0.01f)
        assertEquals(-right.rotation, live.rotation, 0.0001f)
    }

    @Test
    fun `a tap sideways picks the top card in the middle and its neighbour to the right`() {
        val count = 6
        assertEquals(2, cardAt(sideways.topX, sideways.topY, position = 2f, layout = sideways, cardCount = count))
        val right = DeckGeometry.place(3, 2f, sideways)
        // Past the top card's right edge, on the neighbour that peeks out behind it.
        val x = sideways.topX + sideways.card.width * (1f + sideways.lift) / 2f + 20f
        assertEquals(3, cardAt(x, right.centerY, position = 2f, layout = sideways, cardCount = count))
    }
}
