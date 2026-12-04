package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R
import kotlin.random.Random

/** The wallpaper library and its slideshow rules; pure so the rules are unit tested. */
data class WallpaperSettings(
    val entries: List<WallpaperEntry> = emptyList(),
    /** By id, not index: the library is reordered and pruned. Stored under its old key. */
    val currentId: String? = null,
    /** The landscape choice; null leaves the wall to whatever is on it when the screen turns. */
    val landscapeId: String? = null,
    val target: WallpaperTarget = WallpaperTarget.Home,
    val trigger: SlideshowTrigger = SlideshowTrigger.Off,
    val interval: SlideshowInterval = SlideshowInterval.Hourly,
    val shuffle: Boolean = false,
    val includeLive: Boolean = false,
    /** Epoch millis of the last successful change, so a due interval can be recognised. */
    val lastChangedAt: Long = 0L,
    /** Whether the picture's subject is drawn in front of the home screen's widgets. */
    val depthEffect: Boolean = false,
    /** Whether a change between two stills draws the new picture's subject first (live wallpaper only). */
    val outline: Boolean = false,
    val outlineStyle: OutlineStyle = OutlineStyle.Random,
    val outlineReveal: OutlineReveal = OutlineReveal.Random,
    /** How far the phone leans before the wallpaper turns with it (live wallpaper only). */
    val turnSensitivity: TurnSensitivity = TurnSensitivity.Normal,
    /** Wallpaper id after our last home write; a different id means someone else changed it. */
    val homeWallpaperId: Int = NO_WALLPAPER_ID,
    /** Not currentId: a lock-screen-only picture is current but not behind the widgets. */
    val homeEntryId: String? = null,
) {
    fun currentIdFor(orientation: WallpaperOrientation): String? =
        if (orientation == WallpaperOrientation.Portrait) currentId else landscapeId

    /** The choice for [orientation], or null when there is none or it belongs to the other one. */
    fun currentFor(orientation: WallpaperOrientation): WallpaperEntry? =
        entries.firstOrNull { it.id == currentIdFor(orientation) && it.orientation == orientation }

    fun entriesFor(orientation: WallpaperOrientation): List<WallpaperEntry> = entries.filter { it.orientation == orientation }

    /** [entry] becomes the choice of its own orientation; the other one keeps its own. */
    fun withCurrent(entry: WallpaperEntry): WallpaperSettings =
        if (entry.orientation == WallpaperOrientation.Portrait) copy(currentId = entry.id) else copy(landscapeId = entry.id)

    /** Videos only with includeLive and only where Palvera's live wallpaper can play them. */
    fun rotationFor(orientation: WallpaperOrientation, canPlayVideo: Boolean): List<WallpaperEntry> =
        entriesFor(orientation).filter { !it.isVideo || (includeLive && canPlayVideo) }

    /** What is on the home screen, as far as this launcher put it there. */
    val onHome: WallpaperEntry? get() = entries.firstOrNull { it.id == homeEntryId }

    /** Recorded on the current store, not the start snapshot, so pictures added meanwhile stay. */
    fun recordApplied(entry: WallpaperEntry, target: WallpaperTarget, now: Long, homeId: Int): WallpaperSettings {
        if (entries.none { it.id == entry.id }) return this
        val onHome = target != WallpaperTarget.Lock
        return withCurrent(entry).copy(
            lastChangedAt = now,
            homeWallpaperId = if (onHome) homeId else homeWallpaperId,
            homeEntryId = if (onHome) entry.id else homeEntryId,
        )
    }

    val isSlideshow: Boolean
        get() = trigger != SlideshowTrigger.Off &&
            WallpaperOrientation.entries.any { rotationFor(it, canPlayVideo = true).size > 1 }

    /** [tone] measured for [id]; nothing else about the entry changes, and a gone entry is skipped. */
    fun withTone(id: String, tone: Int): WallpaperSettings =
        copy(entries = entries.map { if (it.id == id) it.copy(tone = tone) else it })

    fun withEntry(entry: WallpaperEntry): WallpaperSettings = when {
        entries.any { it.id == entry.id } ->
            copy(entries = entries.map { if (it.id == entry.id) entry else it })

        else -> copy(entries = entries + entry)
    }

    /** Drops a picture, and moves off it if it was the one on the wall for its orientation. */
    fun without(id: String): WallpaperSettings {
        val remaining = entries.filterNot { it.id == id }
        if (remaining.size == entries.size) return this

        fun firstOf(orientation: WallpaperOrientation) = remaining.firstOrNull { it.orientation == orientation }?.id
        return copy(
            entries = remaining,
            currentId = if (currentId == id) firstOf(WallpaperOrientation.Portrait) else currentId,
            landscapeId = if (landscapeId == id) firstOf(WallpaperOrientation.Landscape) else landscapeId,
            homeEntryId = homeEntryId.takeIf { it != id },
        )
    }

    /** Shuffle never returns the current picture, or the slideshow looks stopped. */
    fun advanced(
        orientation: WallpaperOrientation,
        canPlayVideo: Boolean,
        random: Random = Random.Default,
    ): WallpaperSettings {
        val rotation = rotationFor(orientation, canPlayVideo)
        if (rotation.isEmpty()) return this

        val index = rotation.indexOfFirst { it.id == currentIdFor(orientation) }
        val next = when {
            // An unknown current picture starts the sequence rather than skipping to the second.
            index < 0 -> 0
            rotation.size < 2 -> return this
            shuffle -> {
                val others = rotation.indices.filter { it != index }
                others[random.nextInt(others.size)]
            }

            else -> (index + 1) % rotation.size
        }
        return withCurrent(rotation[next])
    }

    fun isDue(now: Long): Boolean =
        trigger == SlideshowTrigger.Interval && now - lastChangedAt >= interval.millis

    /** Counted from the last change, never from now, or the alarm keeps slipping away. */
    fun nextAlarmAt(now: Long, minLead: Long): Long {
        val dueAt = lastChangedAt + interval.millis
        return if (dueAt > now) dueAt else now + minLead
    }

    /** Setting a wallpaper restarts the activity; that restart must not advance again. */
    fun shouldAdvanceOnReturn(now: Long, selfRestartWindow: Long): Boolean =
        trigger == SlideshowTrigger.OnHomeReturn && now - lastChangedAt > selfRestartWindow

    fun encode(): Set<String> = entries.mapIndexed { index, entry -> entry.encode(index) }.toSet()

    companion object {
        /** `getWallpaperId` answers a negative number for "none", so any of those means unknown. */
        const val NO_WALLPAPER_ID = -1

        fun decode(stored: Set<String>): List<WallpaperEntry> = stored
            .mapNotNull(WallpaperEntry::decodePositioned)
            .sortedBy { it.first }
            .map { it.second }
    }
}

/** No labels: the fitting dialog draws each fit in a screen-shaped frame. */
enum class WallpaperFit { Fill, Fit, Stretch }

/** Which wallpaper is written. `Lock` needs Android 7; below it, both mean the home screen. */
enum class WallpaperTarget(@StringRes val shortRes: Int) {
    Home(R.string.wallpaper_target_home),
    Lock(R.string.wallpaper_target_lock),
    Both(R.string.wallpaper_target_both),
    ;
}

enum class SlideshowTrigger(@StringRes val shortRes: Int) {
    Off(R.string.wallpaper_slideshow_off),
    OnHomeReturn(R.string.wallpaper_slideshow_at_home),
    Interval(R.string.wallpaper_slideshow_timer),
}

/** Labels stay minimal: seven share one segmented row and longer ones get cut off. */
enum class SlideshowInterval(@StringRes val shortRes: Int, val minutes: Int) {
    QuarterHour(R.string.wallpaper_interval_15m, 15),
    HalfHour(R.string.wallpaper_interval_30m, 30),
    Hourly(R.string.wallpaper_interval_1h, 60),
    ThreeHourly(R.string.wallpaper_interval_3h, 180),
    SixHourly(R.string.wallpaper_interval_6h, 360),
    TwelveHourly(R.string.wallpaper_interval_12h, 720),
    Daily(R.string.wallpaper_interval_1d, 1440),
    ;

    val millis: Long get() = minutes * MILLIS_PER_MINUTE
}

private const val MILLIS_PER_MINUTE = 60_000L
