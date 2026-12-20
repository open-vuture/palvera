package com.openvuture.palvera.launcher.island

import android.app.PendingIntent
import android.graphics.Bitmap
import com.openvuture.palvera.launcher.NowPlaying

/** Carries only what priority needs (source, key, presence); drawing data lives in [content]. */
data class IslandEvent(
    val source: IslandSourceKind,
    /** Identity across updates: new content for the same key replaces, it does not queue. */
    val key: String,
    val presence: IslandPresence,
    val content: IslandContent,
)

enum class IslandSourceKind {
    /** The quietest: a cable going in is worth a glance, never worth interrupting for. */
    Charging,

    /** Something is playing. It stays for as long as it plays, so it is the floor, not a notice. */
    Media,

    /** An alarm about to go off is the one thing here with a deadline. */
    Alarm,

    /** Arrives, is read, and goes. It wins while it is new because it will not be back. */
    Notification,
}

sealed interface IslandPresence {
    /** Stays until its source removes it; fills the resting capsule and never queues. */
    data object Standing : IslandPresence

    /** Shows for a while, then leaves nothing; the window counts from reaching the front. */
    data object Passing : IslandPresence

    /** Queues like [Passing], then stays like [Standing], so a new track both widens and persists. */
    data object Arriving : IslandPresence
}

/** One shape per source; a shared title and subtitle would fit none of them. */
sealed interface IslandContent {

    data class Media(val nowPlaying: NowPlaying) : IslandContent

    data class Charging(
        /** 0..100, already divided out of the raw level and scale. */
        val percent: Int,
        val isCharging: Boolean,
        val isFull: Boolean,
    ) : IslandContent

    /** Time only: `AlarmManager` publishes no label, repeat rule or app name. */
    data class Alarm(val triggerAtMillis: Long) : IslandContent

    data class Notification(
        /** The platform's key of the notification behind the page, which changes with each new message. */
        val postedKey: String,
        val postedAt: Long,
        val packageName: String,
        val appLabel: String,
        val title: String,
        val text: String,
        val icon: Bitmap?,
        /** Tapping the capsule does what tapping the notification would. Null when it carries none. */
        val open: PendingIntent?,
    ) : IslandContent
}

/** What the capsule is doing right now. The window exists for all but [Hidden]. */
sealed interface IslandState {

    /** Nothing to say. The view is taken out of the window manager entirely. */
    data object Hidden : IslandState

    /** On the home screen with nothing to say: the bare black capsule round the camera. */
    data object Resting : IslandState

    /** One page, hugging the cutout. A glyph either side of the camera, no text. */
    data class Idle(val event: IslandEvent, val page: Int, val pages: Int, val arrivedAt: Long) : IslandState

    /** Opened by a tap. Grows downward out of the capsule. */
    data class Expanded(val event: IslandEvent, val page: Int, val pages: Int, val arrivedAt: Long) : IslandState

    /** Not named `event`: it would clash with the property the visible states declare. */
    val current: IslandEvent?
        get() = when (this) {
            Hidden, Resting -> null
            is Idle -> event
            is Expanded -> event
        }

    val pageCount: Int
        get() = when (this) {
            Hidden, Resting -> 0
            is Idle -> pages
            is Expanded -> pages
        }

    val pageIndex: Int
        get() = when (this) {
            Hidden, Resting -> 0
            is Idle -> page
            is Expanded -> page
        }

    /** `elapsedRealtime` of the last new page, 0 for none; a fresh one runs the line. */
    val lastArrival: Long
        get() = when (this) {
            Hidden, Resting -> 0L
            is Idle -> arrivedAt
            is Expanded -> arrivedAt
        }
}
