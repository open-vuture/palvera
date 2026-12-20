package com.openvuture.palvera.launcher.island

import com.openvuture.palvera.data.IslandSettings

/** One page per thing there is; the page on show changes only when the user swipes. */
internal data class IslandModel(
    val standing: List<IslandEvent> = emptyList(),
    /** Oldest first, so a new one joins at the end and never moves the page on show. */
    val notifications: List<IslandEvent> = emptyList(),
    val selected: String? = null,
    val expanded: Boolean = false,
    /** Kept in [standing] so it comes back the moment the mute lifts. */
    val muted: Set<IslandSourceKind> = emptySet(),
    /** Page key to the post time swiped away: a later post (same key or not) brings the page back. */
    val dismissed: Map<String, Long> = emptyMap(),
    /** Bumped for every batch of new pages: the capsule runs its line instead of switching. */
    val arrivals: Int = 0,
) {
    val pages: List<IslandEvent>
        get() = standing.filterNot { it.source in muted }.sortedBy { PAGE_ORDER.indexOf(it.source) } +
            notifications.filterNot { page -> dismissed[page.key]?.let { page.postedAt <= it } == true }

    val showing: IslandEvent?
        get() = pages.firstOrNull { it.key == selected }

    fun toState(arrivedAt: Long = 0L): IslandState {
        val all = pages
        val shown = showing ?: return IslandState.Hidden
        val page = all.indexOf(shown)
        return if (expanded) {
            IslandState.Expanded(shown, page, all.size, arrivedAt)
        } else {
            IslandState.Idle(shown, page, all.size, arrivedAt)
        }
    }

    /** A passing notice (a cable pulled) takes the page away rather than showing it. */
    fun accept(kind: IslandSourceKind, event: IslandEvent?): IslandModel {
        val rest = standing.filterNot { it.source == kind }
        val stays = event?.takeIf { it.presence != IslandPresence.Passing }
        return withPagesFrom(copy(standing = rest + listOfNotNull(stays)))
    }

    fun acceptNotifications(latest: List<IslandEvent>): IslandModel {
        // An app's page keeps its place when a new message replaces it; new apps join at the end.
        val placed = latest.sortedBy { page -> notifications.indexOfFirst { it.key == page.key }.takeIf { it >= 0 } ?: Int.MAX_VALUE }
        val apps = latest.map { it.key }.toSet()
        // Forgotten once the app has nothing left in the shade.
        val next = withPagesFrom(copy(notifications = placed, dismissed = dismissed.filterKeys { it in apps }))
        // Only a later post on a page that shows is news; an app falling back to an older one is not.
        val renewed = next.pages.any { page ->
            notifications.firstOrNull { it.key == page.key }?.let { page.postedAt > it.postedAt } == true
        }
        return if (renewed) next.copy(arrivals = next.arrivals + 1) else next
    }

    fun turned(step: Int): IslandModel {
        val all = pages
        val at = all.indexOfFirst { it.key == selected }
        if (at < 0) return this
        val next = all.getOrNull(at + step) ?: return this
        return copy(selected = next.key)
    }

    fun toggled(): IslandModel = if (showing == null) this else copy(expanded = !expanded)

    fun closed(): IslandModel = copy(expanded = false)

    fun swipedAway(key: String): IslandModel {
        val shown = showing?.takeIf { expanded && it.key == key } ?: return this
        val next = if (shown.source == IslandSourceKind.Notification) {
            copy(dismissed = dismissed + (shown.key to shown.postedAt), expanded = false)
        } else {
            copy(muted = muted + shown.source, expanded = false)
        }
        return next.withPagesFrom(next, before = pages)
    }

    /** A page coming back from a mute is no news, so no line. */
    fun unmuted(): IslandModel = withPagesFrom(copy(muted = emptySet()), countsArrivals = false)

    fun retaining(allowed: Set<IslandSourceKind>): IslandModel = withPagesFrom(
        countsArrivals = false,
        next =
        copy(
            standing = standing.filter { it.source in allowed },
            notifications = notifications.takeIf { IslandSourceKind.Notification in allowed }.orEmpty(),
            // A source switched off and on again starts fresh rather than staying silently muted.
            muted = muted intersect allowed,
        ),
    )

    /** A page that left hands over to the one now in its place; with nothing on show, a new page shows. */
    private fun withPagesFrom(
        next: IslandModel,
        before: List<IslandEvent> = pages,
        countsArrivals: Boolean = true,
    ): IslandModel {
        val after = next.pages
        val beforeKeys = before.map { it.key }.toSet()
        val added = after.filter { it.key !in beforeKeys }

        val selected = when {
            after.isEmpty() -> null
            after.any { it.key == next.selected } -> next.selected
            next.selected != null && before.any { it.key == next.selected } -> {
                val was = before.indexOfFirst { it.key == next.selected }
                after[was.coerceAtMost(after.size - 1)].key
            }
            else -> (added.lastOrNull() ?: after.first()).key
        }

        return next.copy(
            selected = selected,
            // An open panel whose page left closes rather than showing something else unfolded.
            expanded = next.expanded && selected == this.selected,
            arrivals = next.arrivals + if (countsArrivals && added.isNotEmpty()) 1 else 0,
        )
    }

    private companion object {
        val PAGE_ORDER = listOf(IslandSourceKind.Media, IslandSourceKind.Alarm, IslandSourceKind.Charging)
    }
}

private val IslandEvent.postedAt: Long
    get() = (content as? IslandContent.Notification)?.postedAt ?: 0L

internal fun IslandSettings.activeSources(): Set<IslandSourceKind> = buildSet {
    if (showMedia) add(IslandSourceKind.Media)
    if (showCharging) add(IslandSourceKind.Charging)
    if (showAlarms) add(IslandSourceKind.Alarm)
    if (showNotifications) add(IslandSourceKind.Notification)
}
