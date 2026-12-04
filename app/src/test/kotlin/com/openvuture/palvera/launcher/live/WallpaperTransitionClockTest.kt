package com.openvuture.palvera.launcher.live

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperTransitionClockTest {

    // The clock is a process-wide object: leave it idle for the next test.
    @After
    fun drain() {
        repeat(4) { WallpaperTransitionClock.end() }
        WallpaperTransitionClock.giveUp(WallpaperTransitionClock.announce("drain"))
    }

    @Test
    fun `an announced change runs until the engine has drawn that picture`() {
        WallpaperTransitionClock.announce("new")
        assertTrue(WallpaperTransitionClock.running.value)
        WallpaperTransitionClock.settle("old")
        assertTrue(WallpaperTransitionClock.running.value)
        WallpaperTransitionClock.settle("new")
        assertFalse(WallpaperTransitionClock.running.value)
    }

    @Test
    fun `settling does not end an outline still playing`() {
        WallpaperTransitionClock.announce("new")
        WallpaperTransitionClock.begin()
        WallpaperTransitionClock.settle("new")
        assertTrue(WallpaperTransitionClock.running.value)
        WallpaperTransitionClock.end()
        assertFalse(WallpaperTransitionClock.running.value)
    }

    @Test
    fun `giving up on an older announcement leaves a newer one running`() {
        val older = WallpaperTransitionClock.announce("first")
        val newer = WallpaperTransitionClock.announce("second")
        WallpaperTransitionClock.giveUp(older)
        assertTrue(WallpaperTransitionClock.running.value)
        WallpaperTransitionClock.giveUp(newer)
        assertFalse(WallpaperTransitionClock.running.value)
    }

    @Test
    fun `stays running until the last of two overlapping transitions ends`() {
        WallpaperTransitionClock.begin()
        WallpaperTransitionClock.begin()
        WallpaperTransitionClock.end()
        assertTrue(WallpaperTransitionClock.running.value)
        WallpaperTransitionClock.end()
        assertFalse(WallpaperTransitionClock.running.value)
    }

    @Test
    fun `an unbalanced end does not go negative`() {
        WallpaperTransitionClock.end()
        assertFalse(WallpaperTransitionClock.running.value)
        WallpaperTransitionClock.begin()
        assertTrue(WallpaperTransitionClock.running.value)
        WallpaperTransitionClock.end()
        assertFalse(WallpaperTransitionClock.running.value)
    }

    @Test
    fun `coming down records when`() {
        WallpaperTransitionClock.begin()
        val before = System.nanoTime() / 1_000_000
        WallpaperTransitionClock.end()
        assertTrue((WallpaperTransitionClock.endedAtMs ?: 0) >= before)
    }
}
