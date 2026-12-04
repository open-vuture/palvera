package com.openvuture.palvera.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Projected playback position between session updates; catches bars that drift, freeze or overrun. */
class NowPlayingProgressTest {

    private fun playing(
        position: Long = 0L,
        updatedAt: Long = 0L,
        speed: Float = 1f,
        duration: Long? = 200_000L,
        isPlaying: Boolean = true,
    ) = NowPlaying(
        title = "Track",
        subtitle = "Artist",
        artwork = null,
        isPlaying = isPlaying,
        canSkipNext = true,
        canSkipPrevious = true,
        packageName = "com.example.player",
        position = position,
        positionUpdatedAt = updatedAt,
        playbackSpeed = speed,
        duration = duration,
        canSeek = true,
    )

    @Test
    fun `a playing track has moved on since the session last said anything`() {
        val track = playing(position = 30_000L, updatedAt = 100_000L)

        assertEquals(40_000L, track.positionAt(elapsedRealtime = 110_000L))
    }

    @Test
    fun `a paused track is exactly where it said it was`() {
        val track = playing(position = 30_000L, updatedAt = 100_000L, isPlaying = false)

        assertEquals(30_000L, track.positionAt(elapsedRealtime = 999_000L))
    }

    @Test
    fun `playback speed is respected, so a podcast at one and a half does not drift`() {
        val track = playing(position = 0L, updatedAt = 0L, speed = 1.5f)

        assertEquals(15_000L, track.positionAt(elapsedRealtime = 10_000L))
    }

    @Test
    fun `the projection never runs past the end of the track`() {
        val track = playing(position = 195_000L, updatedAt = 0L, duration = 200_000L)

        assertEquals(200_000L, track.positionAt(elapsedRealtime = 60_000L))
    }

    @Test
    fun `a clock that went backwards does not rewind the track`() {
        // A session may publish a future timestamp; a bar jumping backwards is worse than one standing still.
        val track = playing(position = 30_000L, updatedAt = 100_000L)

        assertEquals(30_000L, track.positionAt(elapsedRealtime = 90_000L))
    }

    @Test
    fun `there is no progress without a length to be a fraction of`() {
        val stream = playing(position = 30_000L, updatedAt = 0L, duration = null)

        assertNull(stream.progressAt(elapsedRealtime = 30_000L))
    }

    @Test
    fun `progress is the share of the way through`() {
        val track = playing(position = 50_000L, updatedAt = 0L, duration = 200_000L, isPlaying = false)

        assertEquals(0.25f, track.progressAt(elapsedRealtime = 0L)!!, 0.001f)
    }
}
