package com.openvuture.palvera.launcher.island

/** Pure decisions apart from IslandController so unit tests cover them; `now` is always an argument. */

/** No tie-break needed: priority is the source's position and there is one standing event per source. */
fun standingWinner(standing: List<IslandEvent>): IslandEvent? =
    standing.maxByOrNull { it.source.priority }

/** Same key replaces in place; empty queue makes it head; else append or keep the higher priority. */
fun admit(queue: List<IslandEvent>, incoming: IslandEvent, queueEvents: Boolean): List<IslandEvent> {
    val existing = queue.indexOfFirst { it.key == incoming.key }
    if (existing >= 0) return queue.toMutableList().apply { this[existing] = incoming }

    if (queue.isEmpty()) return listOf(incoming)
    if (queueEvents) return queue + incoming

    val head = queue.first()
    return if (incoming.source.priority > head.source.priority) listOf(incoming) else queue
}

/** Counted from reaching the head, so a queued event still gets its full read; null if it stays. */
fun windowFor(head: IslandEvent?, windowMillis: Long): Long? = when (head?.presence) {
    IslandPresence.Passing, IslandPresence.Arriving -> windowMillis
    else -> null
}

/** Keeps the queued presence: writing Standing in left the head with no window and stuck the queue. */
fun replaceIfPresent(queue: List<IslandEvent>, event: IslandEvent): List<IslandEvent> {
    val existing = queue.indexOfFirst { it.key == event.key }
    if (existing < 0) return queue

    val queued = queue[existing]
    return queue.toMutableList().apply { this[existing] = event.copy(presence = queued.presence) }
}

/** Withdraws events of sources switched off or taken back; for queue and standing list alike. */
fun retainSources(events: List<IslandEvent>, allowed: Set<IslandSourceKind>): List<IslandEvent> =
    events.filter { it.source in allowed }

/** A passing event beats a standing one while it lasts; then fall back to standing or nothing. */
fun islandStateFor(
    queue: List<IslandEvent>,
    standing: List<IslandEvent>,
    expanded: Boolean = false,
): IslandState {
    val head = queue.firstOrNull()
    val waiting = (queue.size - 1).coerceAtLeast(0)

    return when {
        head != null && expanded -> IslandState.Expanded(head, waiting)
        head != null -> IslandState.Compact(head, waiting)
        else -> {
            val resting = standingWinner(standing) ?: return IslandState.Hidden
            if (expanded) IslandState.Expanded(resting, 0) else IslandState.Idle(resting)
        }
    }
}
