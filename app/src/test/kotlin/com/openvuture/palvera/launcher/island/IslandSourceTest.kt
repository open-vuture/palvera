package com.openvuture.palvera.launcher.island

import android.os.BatteryManager
import com.openvuture.palvera.launcher.NowPlaying
import com.openvuture.palvera.launcher.isWorthShowing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sources are pure functions so these cases need no real device events. */
class IslandSourceTest {

    @Test
    fun `a cable going in is news that stays`() {
        val event = batteryEvent(reading(percent = 40, plugged = AC), previous = reading(40, plugged = 0))

        assertEquals(IslandPresence.Arriving, event?.presence)
        assertEquals(IslandContent.Charging(40, isCharging = true, isFull = false), event?.content)
    }

    @Test
    fun `a cable coming out leaves nothing behind`() {
        val event = batteryEvent(reading(percent = 80, plugged = 0), previous = reading(80, plugged = AC))

        assertEquals(IslandPresence.Passing, event?.presence)
        assertEquals(IslandContent.Charging(80, isCharging = false, isFull = false), event?.content)
    }

    @Test
    fun `a battery nobody is charging says nothing at all`() {
        assertNull(batteryEvent(reading(percent = 60, plugged = 0), previous = reading(60, plugged = 0)))
    }

    @Test
    fun `a percent climbing on the charger updates in place instead of announcing itself`() {
        val event = batteryEvent(reading(percent = 61, plugged = AC), previous = reading(60, plugged = AC))

        assertEquals(IslandPresence.Standing, event?.presence)
    }

    @Test
    fun `reaching full is worth saying once`() {
        val full = reading(percent = 100, plugged = AC, status = BatteryManager.BATTERY_STATUS_FULL)
        val event = batteryEvent(full, previous = reading(99, plugged = AC))

        assertEquals(IslandPresence.Arriving, event?.presence)
        assertEquals(IslandContent.Charging(100, isCharging = false, isFull = true), event?.content)
    }

    @Test
    fun `staying full does not announce itself again`() {
        val full = reading(percent = 100, plugged = AC, status = BatteryManager.BATTERY_STATUS_FULL)

        assertEquals(IslandPresence.Standing, batteryEvent(full, previous = full)?.presence)
    }

    @Test
    fun `the very first reading of a phone already charging is not a notice`() {
        // The sticky broadcast can arrive hours after plugging in; it must not read as news.
        val charging = reading(percent = 70, plugged = AC)

        assertEquals(IslandPresence.Standing, batteryEvent(charging, previous = charging)?.presence)
    }

    @Test
    fun `an alarm in the next hour fills the resting capsule`() {
        val event = alarmEvent(now = NOW, triggerAtMillis = NOW + HALF_HOUR, changed = false)

        assertEquals(IslandPresence.Standing, event?.presence)
    }

    @Test
    fun `an alarm set for tomorrow is not wallpaper`() {
        assertNull(alarmEvent(now = NOW, triggerAtMillis = NOW + TOMORROW, changed = false))
    }

    @Test
    fun `setting one for tomorrow still confirms itself once`() {
        val event = alarmEvent(now = NOW, triggerAtMillis = NOW + TOMORROW, changed = true)

        assertEquals(IslandPresence.Passing, event?.presence)
    }

    @Test
    fun `setting one for the next hour says so and keeps saying so`() {
        val event = alarmEvent(now = NOW, triggerAtMillis = NOW + HALF_HOUR, changed = true)

        assertEquals(IslandPresence.Arriving, event?.presence)
    }

    @Test
    fun `an alarm already past is nothing`() {
        assertNull(alarmEvent(now = NOW, triggerAtMillis = NOW - 1, changed = true))
        assertNull(alarmEvent(now = NOW, triggerAtMillis = 0L, changed = false))
    }

    @Test
    fun `moving an alarm changes its key, so it replaces rather than queues`() {
        val first = alarmEvent(NOW, NOW + HALF_HOUR, changed = true)
        val moved = alarmEvent(NOW, NOW + HALF_HOUR + 1, changed = true)

        assertTrue(first?.key != moved?.key)
    }

    @Test
    fun `nothing playing says nothing`() {
        assertNull(mediaEvent(null, previousTrackKey = null))
    }

    @Test
    fun `a new track announces itself and keeps playing`() {
        val event = mediaEvent(playing(title = "Second"), previousTrackKey = "app:First:Artist")

        assertEquals(IslandPresence.Arriving, event?.presence)
    }

    @Test
    fun `the same track carrying a new position is not news`() {
        val track = playing(title = "First")
        val event = mediaEvent(track, previousTrackKey = trackKeyOf(track))

        assertEquals(IslandPresence.Standing, event?.presence)
    }

    @Test
    fun `a paused track never widens the capsule, even when it is new`() {
        val event = mediaEvent(playing(title = "Second", isPlaying = false), previousTrackKey = "other")

        assertEquals(IslandPresence.Standing, event?.presence)
    }

    @Test
    fun `two apps playing the same title are two different tracks`() {
        val one = playing(title = "News", packageName = "com.example.one")
        val other = playing(title = "News", packageName = "com.example.two")

        assertTrue(trackKeyOf(one) != trackKeyOf(other))
    }

    @Test
    fun `an ordinary notification belongs on the island`() {
        assertTrue(worthShowing())
    }

    @Test
    fun `the launcher's own foreground notice is not shown on the thing that causes it`() {
        assertFalse(worthShowing(packageName = OWN))
    }

    @Test
    fun `a permanent row is a status, not news`() {
        assertFalse(worthShowing(isOngoing = true))
    }

    @Test
    fun `a group header would show everything twice`() {
        assertFalse(worthShowing(isGroupSummary = true))
    }

    @Test
    fun `the player's own notification is left to the media source`() {
        assertFalse(worthShowing(hasMediaSession = true))
    }

    @Test
    fun `a row with nothing to read is not worth widening for`() {
        assertFalse(worthShowing(title = "", text = ""))
        assertFalse(worthShowing(title = "   ", text = " "))
        assertTrue(worthShowing(title = "", text = "Only a body"))
    }

    private fun worthShowing(
        packageName: String = "com.example.chat",
        isOngoing: Boolean = false,
        isGroupSummary: Boolean = false,
        hasMediaSession: Boolean = false,
        title: String = "Anna",
        text: String = "On my way",
    ) = isWorthShowing(
        packageName = packageName,
        ownPackage = OWN,
        isOngoing = isOngoing,
        isGroupSummary = isGroupSummary,
        hasMediaSession = hasMediaSession,
        title = title,
        text = text,
    )

    private fun reading(
        percent: Int,
        plugged: Int,
        status: Int = BatteryManager.BATTERY_STATUS_CHARGING,
    ) = BatteryReading(percent = percent, status = status, plugged = plugged)

    private fun playing(
        title: String,
        packageName: String = "app",
        isPlaying: Boolean = true,
    ) = NowPlaying(
        title = title,
        subtitle = "Artist",
        artwork = null,
        isPlaying = isPlaying,
        canSkipNext = true,
        canSkipPrevious = true,
        packageName = packageName,
        position = 0L,
        positionUpdatedAt = 0L,
        playbackSpeed = 1f,
        duration = null,
        canSeek = false,
    )

    private companion object {
        const val OWN = "com.openvuture.palvera"
        const val AC = BatteryManager.BATTERY_PLUGGED_AC
        const val NOW = 1_700_000_000_000L
        const val HALF_HOUR = 30 * 60 * 1_000L
        const val TOMORROW = 24 * 60 * 60 * 1_000L
    }
}
