package com.openvuture.palvera.ui.island

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.ui.theme.IslandMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins rules once got wrong: sized and centred on the camera hole, widths from content. */
class IslandGeometryTest {

    @Test
    fun theOpenedPanelSpansTheScreenWithTheTopGapAtTheSides() {
        val hole = CutoutMetrics(centerX = 224.dp, centerY = 25.dp, width = 29.dp, height = 29.dp)
        val opened = capsuleBounds(CapsuleSize.Expanded, hole, SCREEN, STATUS_BAR)

        assertEquals(opened.top, opened.left)
        assertEquals(SCREEN - opened.top * 2, opened.width)
    }

    @Test
    fun `the drawn height is a constant, whatever the device says the hole is`() {
        // The camera decides width and centre; the height is a decision, not derived.
        val small = capsuleBounds(CapsuleSize.Idle, hole(height = 12.dp), SCREEN, STATUS_BAR)
        val large = capsuleBounds(CapsuleSize.Idle, hole(height = 60.dp), SCREEN, STATUS_BAR)

        assertEquals(IslandMetrics.collapsedHeight, small.height)
        assertEquals(IslandMetrics.collapsedHeight, large.height)
    }

    @Test
    fun `the capsule is centred on the camera, not flush with the top`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, hole(centerY = 25.dp), SCREEN, STATUS_BAR)

        assertEquals(25.dp, bounds.top + bounds.height / 2)
    }

    @Test
    fun `a hole close to the top edge does not push the capsule off screen`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, hole(centerY = 4.dp), SCREEN, STATUS_BAR)

        assertEquals(0.dp, bounds.top)
    }

    @Test
    fun `the resting capsule is the hole plus air on both sides`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, hole(width = 96.dp), SCREEN, STATUS_BAR)

        assertEquals(96.dp + IslandMetrics.flank * 2, bounds.width)
    }

    @Test
    fun `a pinhole camera still gets a capsule worth looking at`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, hole(width = 8.dp), SCREEN, STATUS_BAR)

        assertTrue(bounds.width >= narrowest())
    }

    @Test
    fun `without a camera the capsule is the narrowest pill`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, null, SCREEN, STATUS_BAR)

        assertEquals(narrowest(), bounds.width)
    }

    @Test
    fun `the capsule is always wider than it is tall`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, hole(width = 8.dp), SCREEN, STATUS_BAR)

        assertTrue(bounds.width >= bounds.height * IslandMetrics.MINIMUM_ASPECT)
    }

    @Test
    fun `the capsule is centred on the camera horizontally`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, hole(centerX = 120.dp), SCREEN, STATUS_BAR)

        assertEquals(120.dp, bounds.left + bounds.width / 2)
    }

    @Test
    fun `a camera near the edge does not push the capsule off the screen`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, hole(centerX = 10.dp), SCREEN, STATUS_BAR)

        assertTrue("left edge on screen", bounds.left >= IslandMetrics.edgeMargin)
        assertTrue(
            "right edge on screen",
            bounds.left + bounds.width <= SCREEN - IslandMetrics.edgeMargin,
        )
    }

    @Test
    fun `the opened panel grows downward and leaves the collapsed part alone`() {
        val idle = capsuleBounds(CapsuleSize.Idle, hole(), SCREEN, STATUS_BAR)
        val expanded = capsuleBounds(CapsuleSize.Expanded, hole(), SCREEN, STATUS_BAR)

        assertEquals(idle.height + IslandMetrics.expandedTextHeight, expanded.height)
        // Its top is the side gap, which a camera right at the edge pushes down to the floor.
        assertEquals(expandedMargin(idle.top), expanded.top)
    }

    @Test
    fun `the player's panel gets more room than a line of text`() {
        val text = capsuleBounds(CapsuleSize.Expanded, hole(), SCREEN, STATUS_BAR)
        val media = capsuleBounds(
            CapsuleSize.Expanded,
            hole(),
            SCREEN,
            STATUS_BAR,
            IslandMetrics.expandedMediaHeight,
        )

        assertTrue(media.height > text.height)
    }

    @Test
    fun `a device with no cutout gets a plain pill in the middle`() {
        val bounds = capsuleBounds(CapsuleSize.Idle, cutout = null, SCREEN, STATUS_BAR)

        assertEquals(SCREEN / 2, bounds.left + bounds.width / 2)
        // Centred on the status bar would put half of it off the screen, so it sits at the edge.
        assertEquals(0.dp, bounds.top)
    }

    @Test
    fun `a forced width and height are taken as given`() {
        val bounds = capsuleBounds(
            CapsuleSize.Idle,
            hole(),
            SCREEN,
            STATUS_BAR,
            placement = IslandPlacement(width = 200.dp, height = 36.dp),
        )

        assertEquals(200.dp, bounds.width)
        assertEquals(36.dp, bounds.height)
    }

    @Test
    fun `a forced width is the resting one, not the opened one`() {
        val forced = IslandPlacement(width = 100.dp)
        val idle = capsuleBounds(CapsuleSize.Idle, hole(), SCREEN, STATUS_BAR, placement = forced)
        val opened = capsuleBounds(CapsuleSize.Expanded, hole(), SCREEN, STATUS_BAR, placement = forced)

        assertEquals(100.dp, idle.width)
        assertTrue(opened.width > idle.width)
    }

    @Test
    fun `an offset moves the capsule`() {
        val plain = capsuleBounds(CapsuleSize.Idle, hole(), SCREEN, STATUS_BAR)
        val moved = capsuleBounds(
            CapsuleSize.Idle,
            hole(),
            SCREEN,
            STATUS_BAR,
            placement = IslandPlacement(offsetX = 20.dp, offsetY = 12.dp),
        )

        assertEquals(plain.left + 20.dp, moved.left)
        assertEquals(plain.top + 12.dp, moved.top)
    }

    @Test
    fun `an offset can never push the capsule off the screen`() {
        val moved = capsuleBounds(
            CapsuleSize.Idle,
            hole(),
            SCREEN,
            STATUS_BAR,
            placement = IslandPlacement(offsetX = 400.dp, offsetY = -400.dp),
        )

        assertTrue(moved.left + moved.width <= SCREEN - IslandMetrics.edgeMargin)
        assertEquals(0.dp, moved.top)
    }

    @Test
    fun `over an app the island is a ring just round the camera, centred on it`() {
        val camera = hole(centerX = 200.dp, centerY = 25.dp, width = 29.dp, height = 29.dp)
        val ring = capsuleBounds(CapsuleSize.Ring, camera, SCREEN, STATUS_BAR)

        val expected = 29.dp + (IslandMetrics.ringGap + IslandMetrics.ringStroke) * 2
        assertEquals(expected, ring.width)
        assertEquals(expected, ring.height)
        assertEquals(200.dp, ring.left + ring.width / 2)
        assertEquals(25.dp, ring.top + ring.height / 2)
    }

    @Test
    fun `the user's capsule size does not stretch the ring`() {
        val forced = IslandPlacement(width = 200.dp, height = 60.dp)
        val ring = capsuleBounds(CapsuleSize.Ring, hole(), SCREEN, STATUS_BAR, placement = forced)

        assertEquals(ring.width, ring.height)
        assertTrue(ring.width < 60.dp)
    }

    /** The camera hole itself, the way `rememberCutoutMetrics` reports it. */
    private fun hole(
        centerX: Dp = SCREEN / 2,
        centerY: Dp = 25.dp,
        width: Dp = 29.dp,
        height: Dp = 29.dp,
    ) = CutoutMetrics(centerX = centerX, centerY = centerY, width = width, height = height)

    /** Derived from the capsule height, which follows the hole. */
    private fun narrowest(): Dp = maxOf(
        IslandMetrics.minimumWidth,
        IslandMetrics.collapsedHeight * IslandMetrics.MINIMUM_ASPECT,
    )

    private companion object {
        /** A Pixel-sized phone in dp. */
        val SCREEN = 448.dp
        val STATUS_BAR = 28.dp
    }
}
