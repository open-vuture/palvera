package com.openvuture.palvera.launcher.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Cases otherwise only reproducible with a cable, a song starting and a message arriving. */
class IslandPriorityTest {

    @Test
    fun `nothing standing means nothing to rest on`() {
        assertNull(standingWinner(emptyList()))
    }

    @Test
    fun `the higher priority source fills the resting capsule`() {
        val charging = event(IslandSourceKind.Charging, "battery")
        val media = event(IslandSourceKind.Media, "track")

        assertEquals(media, standingWinner(listOf(charging, media)))
    }

    @Test
    fun `no two sources can rank equally`() {
        // The reason `standingWinner` needs no tie-break: a priority is a position in the enum.
        val ranks = IslandSourceKind.entries.map { it.priority }

        assertEquals(ranks.size, ranks.toSet().size)
    }

    @Test
    fun `the same event arriving again replaces itself rather than queueing behind itself`() {
        val first = event(IslandSourceKind.Notification, "chat:1", IslandPresence.Passing)
        val updated = first.copy(content = IslandContent.Alarm(triggerAtMillis = 1L))

        val queue = admit(listOf(first), updated, queueEvents = true)

        assertEquals(1, queue.size)
        assertEquals(updated, queue.single())
    }

    @Test
    fun `with the queue on a second event waits its turn`() {
        val first = event(IslandSourceKind.Notification, "chat:1", IslandPresence.Passing)
        val second = event(IslandSourceKind.Notification, "chat:2", IslandPresence.Passing)

        val queue = admit(listOf(first), second, queueEvents = true)

        assertEquals(listOf(first, second), queue)
    }

    @Test
    fun `with the queue off the more important of the two survives`() {
        val charging = event(IslandSourceKind.Charging, "battery", IslandPresence.Passing)
        val notification = event(IslandSourceKind.Notification, "chat", IslandPresence.Passing)

        assertEquals(listOf(notification), admit(listOf(charging), notification, queueEvents = false))
    }

    @Test
    fun `with the queue off the less important one is dropped, not shown`() {
        val notification = event(IslandSourceKind.Notification, "chat", IslandPresence.Passing)
        val charging = event(IslandSourceKind.Charging, "battery", IslandPresence.Passing)

        assertEquals(listOf(notification), admit(listOf(notification), charging, queueEvents = false))
    }

    @Test
    fun `an arriving event never displaces what is being read`() {
        val head = event(IslandSourceKind.Charging, "battery", IslandPresence.Passing)
        val better = event(IslandSourceKind.Notification, "chat", IslandPresence.Passing)

        // Queueing on, so the better one waits rather than cutting the first one short.
        assertEquals(listOf(head, better), admit(listOf(head), better, queueEvents = true))
    }

    @Test
    fun `only a queueing presence has a window`() {
        assertEquals(4_000L, windowFor(event(IslandSourceKind.Media, "a", IslandPresence.Passing), 4_000L))
        assertEquals(4_000L, windowFor(event(IslandSourceKind.Media, "a", IslandPresence.Arriving), 4_000L))
        assertNull(windowFor(event(IslandSourceKind.Media, "a", IslandPresence.Standing), 4_000L))
        assertNull(windowFor(null, 4_000L))
    }

    @Test
    fun `refreshing an event in the queue leaves its place alone`() {
        val first = event(IslandSourceKind.Notification, "a", IslandPresence.Passing)
        val second = event(IslandSourceKind.Media, "b", IslandPresence.Arriving)
        val refreshed = second.copy(content = IslandContent.Charging(50, true, false))

        val queue = replaceIfPresent(listOf(first, second), refreshed)

        assertEquals(listOf(first, refreshed), queue)
    }

    @Test
    fun `a refreshed entry keeps the window it queued with`() {
        // Writing the standing role into the queue left the head windowless, blocking everything behind it.
        val announced = event(IslandSourceKind.Media, "b", IslandPresence.Arriving)
        val update = announced.copy(presence = IslandPresence.Standing)

        val queue = replaceIfPresent(listOf(announced), update)

        assertEquals(IslandPresence.Arriving, queue.single().presence)
        assertEquals(4_000L, windowFor(queue.first(), 4_000L))
    }

    @Test
    fun `refreshing something that is not queued changes nothing`() {
        val queue = listOf(event(IslandSourceKind.Notification, "a", IslandPresence.Passing))
        val stranger = event(IslandSourceKind.Media, "b", IslandPresence.Arriving)

        assertSame(queue, replaceIfPresent(queue, stranger))
    }

    @Test
    fun `a source that was switched off is withdrawn from both lists`() {
        val media = event(IslandSourceKind.Media, "track")
        val charging = event(IslandSourceKind.Charging, "battery")

        val kept = retainSources(listOf(media, charging), setOf(IslandSourceKind.Media))

        assertEquals(listOf(media), kept)
    }

    @Test
    fun `a passing event beats a standing one while it lasts`() {
        val playing = event(IslandSourceKind.Media, "track")
        val message = event(IslandSourceKind.Notification, "chat", IslandPresence.Passing)

        val state = islandStateFor(queue = listOf(message), standing = listOf(playing))

        assertEquals(IslandState.Compact(message, waiting = 0), state)
    }

    @Test
    fun `the queue's tail is counted, not shown`() {
        val first = event(IslandSourceKind.Notification, "a", IslandPresence.Passing)
        val second = event(IslandSourceKind.Notification, "b", IslandPresence.Passing)
        val third = event(IslandSourceKind.Notification, "c", IslandPresence.Passing)

        val state = islandStateFor(queue = listOf(first, second, third), standing = emptyList())

        assertEquals(IslandState.Compact(first, waiting = 2), state)
    }

    @Test
    fun `an empty queue falls back to what is still standing`() {
        val playing = event(IslandSourceKind.Media, "track")

        assertEquals(IslandState.Idle(playing), islandStateFor(emptyList(), listOf(playing)))
    }

    @Test
    fun `nothing at all is hidden, not an empty capsule`() {
        assertEquals(IslandState.Hidden, islandStateFor(emptyList(), emptyList()))
    }

    @Test
    fun `an opened panel shows whatever the capsule was showing`() {
        val playing = event(IslandSourceKind.Media, "track")

        val state = islandStateFor(emptyList(), listOf(playing), expanded = true)

        assertEquals(IslandState.Expanded(playing, waiting = 0), state)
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
