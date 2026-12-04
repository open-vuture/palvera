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

/** Declaration order is the priority, lowest first. */
enum class IslandSourceKind {
    /** The quietest: a cable going in is worth a glance, never worth interrupting for. */
    Charging,

    /** Something is playing. It stays for as long as it plays, so it is the floor, not a notice. */
    Media,

    /** An alarm about to go off is the one thing here with a deadline. */
    Alarm,

    /** Arrives, is read, and goes. It wins while it is new because it will not be back. */
    Notification,
    ;

    val priority: Int get() = ordinal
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
        val packageName: String,
        val appLabel: String,
        val title: String,
        val text: String,
        val icon: Bitmap?,
        /** Tapping the capsule does what tapping the notification would. Null when it carries none. */
        val open: PendingIntent?,
    ) : IslandContent
}

/** What the capsule is doing right now. The window exists only for the last three. */
sealed interface IslandState {

    /** Nothing to say. The view is taken out of the window manager entirely. */
    data object Hidden : IslandState

    /** A standing event, hugging the cutout. A glyph either side of the camera, no text. */
    data class Idle(val event: IslandEvent) : IslandState

    /** A passing event, or a standing one just after it arrived. One line, widened. */
    data class Compact(val event: IslandEvent, val waiting: Int) : IslandState

    /** Opened by a tap. Grows downward out of the capsule. */
    data class Expanded(val event: IslandEvent, val waiting: Int) : IslandState

    /** Not named `event`: it would clash with the property the visible states declare. */
    val current: IslandEvent?
        get() = when (this) {
            Hidden -> null
            is Idle -> event
            is Compact -> event
            is Expanded -> event
        }
}
