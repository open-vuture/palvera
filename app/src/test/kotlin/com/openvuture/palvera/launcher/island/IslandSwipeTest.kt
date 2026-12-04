package com.openvuture.palvera.launcher.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a swipe on the opened panel leaves behind, and what an unlock gives back. */
class IslandSwipeTest {

    @Test
    fun `swiping a notification shows the next one`() {
        val first = event(IslandSourceKind.Notification, "chat:1", IslandPresence.Passing)
        val second = event(IslandSourceKind.Notification, "chat:2", IslandPresence.Passing)
        val model = IslandModel(queue = listOf(first, second), expanded = true)

        val after = model.swipedAway("chat:1")

        assertEquals(IslandState.Compact(second, 0), after.toState())
    }

    @Test
    fun `swiping the player hides it and the capsule falls back to nothing`() {
        val track = event(IslandSourceKind.Media, "player:song")
        val model = IslandModel(standing = listOf(track), expanded = true)

        assertEquals(IslandState.Hidden, model.swipedAway("player:song").toState())
    }

    @Test
    fun `a new track while the player is swiped away does not bring it back`() {
        val muted = IslandModel(standing = listOf(event(IslandSourceKind.Media, "player:one")), expanded = true)
            .swipedAway("player:one")
        val next = event(IslandSourceKind.Media, "player:two", IslandPresence.Arriving)

        val after = muted.accept(IslandSourceKind.Media, next, queueEvents = true)

        assertEquals(IslandState.Hidden, after.toState())
        assertTrue(after.queue.isEmpty())
    }

    @Test
    fun `unlocking shows the player again with the current track`() {
        val muted = IslandModel(standing = listOf(event(IslandSourceKind.Media, "player:one")), expanded = true)
            .swipedAway("player:one")
        val next = event(IslandSourceKind.Media, "player:two", IslandPresence.Arriving)

        val unlocked = muted.accept(IslandSourceKind.Media, next, queueEvents = true).unmuted()

        assertEquals(IslandState.Idle(next), unlocked.toState())
    }

    @Test
    fun `notifications still arrive while the player is swiped away`() {
        val muted = IslandModel(standing = listOf(event(IslandSourceKind.Media, "player:one")), expanded = true)
            .swipedAway("player:one")
        val message = event(IslandSourceKind.Notification, "chat:1", IslandPresence.Passing)

        val after = muted.accept(IslandSourceKind.Notification, message, queueEvents = true)

        assertEquals(IslandState.Compact(message, 0), after.toState())
    }

    @Test
    fun `a swipe that lands after the panel changed does nothing`() {
        val first = event(IslandSourceKind.Notification, "chat:1", IslandPresence.Passing)
        val second = event(IslandSourceKind.Notification, "chat:2", IslandPresence.Passing)
        val model = IslandModel(queue = listOf(second), expanded = true)

        // chat:1 was withdrawn during the leave animation; chat:2 must not go unread with it.
        assertEquals(model, model.swipedAway(first.key))
    }

    @Test
    fun `a swipe on a closed panel does nothing`() {
        val track = event(IslandSourceKind.Media, "player:song")
        val model = IslandModel(standing = listOf(track), expanded = false)

        assertEquals(model, model.swipedAway("player:song"))
    }

    @Test
    fun `a swipe with nothing showing does nothing`() {
        assertEquals(IslandModel(expanded = true), IslandModel(expanded = true).swipedAway("any"))
    }

    @Test
    fun `swiping a just-arrived track takes its notice out of the queue too`() {
        val track = event(IslandSourceKind.Media, "player:song", IslandPresence.Arriving)
        val model = IslandModel(standing = listOf(track), queue = listOf(track), expanded = true)

        val after = model.swipedAway("player:song")

        assertTrue(after.queue.isEmpty())
        assertEquals(IslandState.Hidden, after.toState())
    }

    @Test
    fun `a muted source that stops is forgotten, and comes back fresh`() {
        val muted = IslandModel(standing = listOf(event(IslandSourceKind.Charging, "battery")), expanded = true)
            .swipedAway("battery")
        val unplugged = event(IslandSourceKind.Charging, "battery", IslandPresence.Passing)

        val afterPassing = muted.accept(IslandSourceKind.Charging, unplugged, queueEvents = true)
        val afterWithdraw = muted.accept(IslandSourceKind.Charging, null, queueEvents = true)

        assertTrue(afterPassing.standing.isEmpty() && afterPassing.queue.isEmpty())
        assertTrue(afterWithdraw.standing.isEmpty())
        assertEquals(IslandState.Hidden, afterPassing.unmuted().toState())
    }

    @Test
    fun `switching a muted source off clears its mute`() {
        val muted = IslandModel(standing = listOf(event(IslandSourceKind.Media, "player:song")), expanded = true)
            .swipedAway("player:song")

        val off = muted.retaining(setOf(IslandSourceKind.Notification))

        assertTrue(off.muted.isEmpty())
    }

    private fun event(
        source: IslandSourceKind,
        key: String,
        presence: IslandPresence = IslandPresence.Standing,
    ) = IslandEvent(
        source = source,
        key = key,
        presence = presence,
        content = IslandContent.Charging(percent = 50, isCharging = true, isFull = false),
    )
}
