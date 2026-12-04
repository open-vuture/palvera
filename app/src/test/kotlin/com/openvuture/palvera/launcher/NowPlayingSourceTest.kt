package com.openvuture.palvera.launcher

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phantom sessions (telecom, idle Bluetooth) must not show the player; local outranks remote. */
class NowPlayingSourceTest {

    @Test
    fun `something is playing right now`() {
        assertTrue(isWorthShowing(PlaybackState.STATE_PLAYING))
        assertTrue(isWorthShowing(PlaybackState.STATE_BUFFERING))
    }

    @Test
    fun `paused keeps the controls, but only for something that played`() {
        // A paused track past its start is the user wanting the controls back.
        assertTrue(isWorthShowing(PlaybackState.STATE_PAUSED, positionMs = 12_000L))
    }

    @Test
    fun `a session that has never played is not a player`() {
        // Apps create idle sessions at position zero constantly; showing them flashed an empty widget.
        assertFalse(isWorthShowing(PlaybackState.STATE_PAUSED, positionMs = 0L))
    }

    @Test
    fun `the states the system's own stacks sit in are not playback`() {
        assertFalse(isWorthShowing(PlaybackState.STATE_NONE))
        assertFalse(isWorthShowing(PlaybackState.STATE_STOPPED))
        assertFalse(isWorthShowing(PlaybackState.STATE_ERROR))
        assertFalse(isWorthShowing(PlaybackState.STATE_CONNECTING))
        assertFalse(isWorthShowing(null))
    }

    @Test
    fun `playback on this phone beats playback it is only a remote control for`() {
        // Ranking a KDE Connect session first would put the controls on the wrong machine.
        val local = rankOfSession(PlaybackState.STATE_PLAYING, positionMs = 0L, isLocal = true)
        val remote = rankOfSession(PlaybackState.STATE_PLAYING, positionMs = 0L, isLocal = false)

        assertTrue(local!! < remote!!)
    }

    @Test
    fun `something playing beats something paused, on either machine`() {
        val remotePlaying = rankOfSession(PlaybackState.STATE_PLAYING, 0L, isLocal = false)!!
        val localPaused = rankOfSession(PlaybackState.STATE_PAUSED, 12_000L, isLocal = true)!!
        val remotePaused = rankOfSession(PlaybackState.STATE_PAUSED, 12_000L, isLocal = false)!!

        assertTrue(remotePlaying < localPaused)
        assertTrue(localPaused < remotePaused)
    }

    @Test
    fun `a remote player is still shown when nothing here is playing`() {
        // It is the only answer to "what is playing", which is what the widget is for.
        assertNotNull(rankOfSession(PlaybackState.STATE_PLAYING, 0L, isLocal = false))
    }

    @Test
    fun `a session not worth showing has no rank at all, wherever it plays`() {
        assertNull(rankOfSession(PlaybackState.STATE_ERROR, 0L, isLocal = true))
        assertNull(rankOfSession(PlaybackState.STATE_PAUSED, 0L, isLocal = true))
        assertNull(rankOfSession(null, 0L, isLocal = false))
    }

    @Test
    fun `buffering counts as playing, so a stream that just started keeps its place`() {
        assertEquals(
            rankOfSession(PlaybackState.STATE_PLAYING, 0L, isLocal = true),
            rankOfSession(PlaybackState.STATE_BUFFERING, 0L, isLocal = true),
        )
    }

    @Test
    fun `a position on a state that never shows changes nothing`() {
        // Only paused reads the position; a leftover position does not make stopped worth showing.
        assertFalse(isWorthShowing(PlaybackState.STATE_STOPPED, positionMs = 90_000L))
        assertFalse(isWorthShowing(PlaybackState.STATE_ERROR, positionMs = 90_000L))
    }
}
