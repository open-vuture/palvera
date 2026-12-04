package com.openvuture.palvera.launcher.island

import com.openvuture.palvera.launcher.NowPlaying
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold

/** Adds to `NowPlayingSource` only whether a change is news (a new track) for the island. */
class MediaIslandSource {

    /** [nowPlaying] is already filtered of ghost sessions (telecom, Bluetooth in an error state). */
    fun observe(nowPlaying: Flow<NowPlaying?>): Flow<IslandEvent?> = nowPlaying
        .runningFold(MediaStep(null, null, first = true)) { previous, current ->
            MediaStep(previous = previous.current, current = current, first = false)
        }
        .map { step ->
            // First reading compares to itself, so a playing track does not pop open on every restart.
            val previousKey = if (step.first) trackKeyOf(step.current) else trackKeyOf(step.previous)
            mediaEvent(step.current, previousKey)
        }
}

/** Two consecutive readings, so a track change can be told from a position update. */
private data class MediaStep(
    val previous: NowPlaying?,
    val current: NowPlaying?,
    /** True for the reading that arrives on subscribing, which is a state and not a change. */
    val first: Boolean,
)

/** Track identity including the package, so the same title in two apps still counts as a switch. */
fun trackKeyOf(nowPlaying: NowPlaying?): String? =
    nowPlaying?.let { "${it.packageName}:${it.title}:${it.subtitle}" }

/** Null when nothing plays; paused counts, since only sessions that once played get here. */
fun mediaEvent(nowPlaying: NowPlaying?, previousTrackKey: String?): IslandEvent? {
    val playing = nowPlaying ?: return null
    val key = trackKeyOf(playing) ?: return null

    return IslandEvent(
        source = IslandSourceKind.Media,
        key = key,
        // A new track is Arriving; later updates are the same track with a new position.
        presence = if (key != previousTrackKey && playing.isPlaying) {
            IslandPresence.Arriving
        } else {
            IslandPresence.Standing
        },
        content = IslandContent.Media(playing),
    )
}

