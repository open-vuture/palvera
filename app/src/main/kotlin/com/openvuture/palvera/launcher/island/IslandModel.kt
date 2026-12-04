package com.openvuture.palvera.launcher.island

import com.openvuture.palvera.data.IslandSettings

/** The island's whole state, as data. Every transition below is a pure function of it. */
internal data class IslandModel(
    /** One entry per source at most: a source has a current state, not a history. */
    val standing: List<IslandEvent> = emptyList(),
    val queue: List<IslandEvent> = emptyList(),
    val expanded: Boolean = false,
    /** Still kept in [standing] so the current track shows the moment the mute lifts. */
    val muted: Set<IslandSourceKind> = emptySet(),
) {
    /** What the capsule is showing, which is the head of the queue or whatever is standing. */
    val showing: IslandEvent?
        get() = queue.firstOrNull() ?: standingWinner(audible)

    fun toState(): IslandState = islandStateFor(queue, audible, expanded)

    private val audible: List<IslandEvent>
        get() = standing.filterNot { it.source in muted }

    /** A source speaks only for itself; null withdraws everything of it. */
    fun accept(kind: IslandSourceKind, event: IslandEvent?, queueEvents: Boolean): IslandModel {
        val standingRest = standing.filterNot { it.source == kind }

        // Muted: remembered, never announced, or a new track would bring the capsule straight back.
        if (kind in muted) {
            val stays = event?.takeIf { it.presence != IslandPresence.Passing }
            return copy(standing = standingRest + listOfNotNull(stays))
        }

        return when (event?.presence) {
            // Withdrawn: an open panel closes unless something else in the queue holds it.
            null -> {
                val queueRest = queue.filterNot { it.source == kind }
                copy(
                    standing = standingRest,
                    queue = queueRest,
                    expanded = expanded && queueRest.isNotEmpty(),
                )
            }

            // Only refresh this entry; stripping it would cut a running notice short on the next update.
            IslandPresence.Standing ->
                copy(standing = standingRest + event, queue = replaceIfPresent(queue, event))

            // News that stays. It queues and it stands, so nothing blinks out when its window ends.
            IslandPresence.Arriving ->
                copy(standing = standingRest + event, queue = admit(queue, event, queueEvents))

            // News that goes. Nothing of it is left standing once it has been read.
            IslandPresence.Passing ->
                copy(standing = standingRest, queue = admit(queue, event, queueEvents))
        }
    }

    /** A source with something standing is muted; anything else is dropped. */
    fun swipedAway(key: String): IslandModel {
        // Only the swiped panel: the head may have changed during the leave animation.
        val shown = showing?.takeIf { expanded && it.key == key } ?: return this
        val stands = standing.any { it.source == shown.source }
        if (!stands) return dropHead()

        return copy(
            queue = queue.filterNot { it.source == shown.source },
            expanded = false,
            muted = muted + shown.source,
        )
    }

    /** Closes the panel too, or the next event would show already unfolded. */
    fun dropHead(): IslandModel = copy(queue = queue.drop(1), expanded = false)

    /** Every mute lifted: the user is back. */
    fun unmuted(): IslandModel = copy(muted = emptySet())

    fun retaining(allowed: Set<IslandSourceKind>): IslandModel = copy(
        standing = retainSources(standing, allowed),
        queue = retainSources(queue, allowed),
        // A source switched off and on again starts fresh rather than staying silently muted.
        muted = muted intersect allowed,
    )
}

internal fun IslandSettings.activeSources(): Set<IslandSourceKind> = buildSet {
    if (showMedia) add(IslandSourceKind.Media)
    if (showCharging) add(IslandSourceKind.Charging)
    if (showAlarms) add(IslandSourceKind.Alarm)
    if (showNotifications) add(IslandSourceKind.Notification)
}
