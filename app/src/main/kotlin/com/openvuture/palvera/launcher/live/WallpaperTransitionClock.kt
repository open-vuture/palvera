package com.openvuture.palvera.launcher.live

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether a wallpaper change runs; in-process on purpose, outlines counted under one lock. */
object WallpaperTransitionClock {
    private var outlines = 0
    private var turns = 0
    private var announcedId: String? = null
    private var announcements = 0
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    /** Last clock-down (nanoTime ms); outside composition so a recreated activity keeps the pause. */
    @Volatile
    var endedAtMs: Long? = null
        private set

    /** Whether anything but a turn was up since the clock last went up: only that earns the pause. */
    private var changedPicture = false

    /** The user picked [entryId]; called before it is stored. Returns a ticket for [giveUp]. */
    @Synchronized
    fun announce(entryId: String): Int {
        announcedId = entryId
        publish()
        return ++announcements
    }

    /** Whether the user picked [entryId] and it has not been drawn yet: only such a change plays an effect. */
    @Synchronized
    fun isAnnounced(entryId: String): Boolean = entryId == announcedId

    /** Drops an announced change the engine never drew, unless a newer one was announced since. */
    @Synchronized
    fun giveUp(ticket: Int) {
        if (ticket != announcements) return
        announcedId = null
        publish()
    }

    /** Another picture redrawn meanwhile (Pixel redraws after a pick) leaves the announcement standing. */
    @Synchronized
    fun settle(entryId: String) {
        if (entryId != announcedId) return
        announcedId = null
        publish()
    }

    @Synchronized
    fun begin() {
        outlines++
        publish()
    }

    @Synchronized
    fun end() {
        outlines = maxOf(0, outlines - 1)
        publish()
    }

    /** The phone is being turned ([TurnTransition]): the widgets belong to one orientation. */
    @Synchronized
    fun beginTurn() {
        turns++
        publish()
    }

    @Synchronized
    fun endTurn() {
        turns = maxOf(0, turns - 1)
        turnEndedAtMs = System.nanoTime() / NANOS_PER_MS
        publish()
    }

    /** The engine settles a turn before the launcher recomposes, so the launcher must not wait for one. */
    @Volatile
    var turnEndedAtMs: Long? = null
        private set

    /** A turn alone leaves [endedAtMs]: widgets come straight back, a running pick pause is kept. */
    private fun publish() {
        val pictureChanging = announcedId != null || outlines > 0
        val running = pictureChanging || turns > 0
        if (!_running.value && running) changedPicture = false
        if (pictureChanging) changedPicture = true
        if (_running.value && !running && changedPicture) endedAtMs = System.nanoTime() / NANOS_PER_MS
        _running.value = running
    }

    private const val NANOS_PER_MS = 1_000_000L
}
