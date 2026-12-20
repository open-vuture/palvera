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
    /** A random picture for the side the screen turns to next; works alongside the trigger. */
    val newOnTurn: Boolean = false,
    /** Pictures already shown in this random round, per side; every one comes up once before any repeats. */
    val shownPortrait: Set<String> = emptySet(),
    val shownLandscape: Set<String> = emptySet(),
    /** Epoch millis of the last successful change, so a due interval can be recognised. */
    val lastChangedAt: Long = 0L,
    /** Whether the picture's subject is drawn in front of the home screen's widgets. */
    val depthEffect: Boolean = false,
    val transitions: TransitionChoice = TransitionChoice(),
    /** How far the phone leans before the wallpaper turns with it (live wallpaper only). */
    val turnSensitivity: TurnSensitivity = TurnSensitivity.Normal,
    /** Wallpaper id after our last home write; a different id means someone else changed it. */
    val homeWallpaperId: Int = NO_WALLPAPER_ID,
    /** Not currentId: a lock-screen-only picture is current but not behind the widgets. */
    val homeEntryId: String? = null,
) {
    /** Outline changes come with the depth effect; its subject maps are kept while it is on, so toggling one effect never rebuilds them all. */
    val outline: Boolean get() = depthEffect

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

    /** The random-wallpaper gesture's pick: another picture of the current one's kind, still or video. */
    fun randomOfSameKind(orientation: WallpaperOrientation, random: Random = Random.Default): WallpaperEntry? {
        // The home screen's picture, not the choice: a lock-only pick moves the choice but not the home screen.
        val upNow = onHome?.takeIf { it.orientation == orientation } ?: currentFor(orientation)
        val video = upNow?.isVideo ?: false
        val others = entriesFor(orientation).filter { it.isVideo == video && it.id != upNow?.id && it.id != currentIdFor(orientation) }
        return if (others.isEmpty()) null else others[random.nextInt(others.size)]
    }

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
            shownPortrait = shownPortrait - id,
            shownLandscape = shownLandscape - id,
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
            shuffle -> return randomNext(orientation, rotation, random)
            else -> (index + 1) % rotation.size
        }
        return withCurrent(rotation[next])
    }

    fun shownFor(orientation: WallpaperOrientation): Set<String> =
        if (orientation == WallpaperOrientation.Portrait) shownPortrait else shownLandscape

    private fun withShown(orientation: WallpaperOrientation, shown: Set<String>): WallpaperSettings =
        if (orientation == WallpaperOrientation.Portrait) copy(shownPortrait = shown) else copy(shownLandscape = shown)

    /** A random picture not yet shown in this round, never the current one (notes: Random rounds). */
    private fun randomNext(orientation: WallpaperOrientation, rotation: List<WallpaperEntry>, random: Random): WallpaperSettings {
        val current = currentIdFor(orientation)
        var shown = shownFor(orientation).filterTo(mutableSetOf()) { id -> rotation.any { it.id == id } }
        current?.let(shown::add)
        var fresh = rotation.filter { it.id !in shown }
        if (fresh.isEmpty()) {
            shown = listOfNotNull(current).toMutableSet()
            fresh = rotation.filter { it.id != current }
        }
        if (fresh.isEmpty()) return this
        val picked = fresh[random.nextInt(fresh.size)]
        return withCurrent(picked).withShown(orientation, shown + picked.id)
    }

    /** The other orientation's next picture after a turn to [arrived], at random; null when there is none. */
    fun pickedForNextTurn(
        arrived: WallpaperOrientation,
        canPlayVideo: Boolean,
        random: Random = Random.Default,
    ): WallpaperSettings? {
        if (!newOnTurn || trigger == SlideshowTrigger.Off) return null
        // Without its own picture the arrived side shows the other one, which must not change under the eye.
        if (currentFor(arrived) == null) return null
        val other = WallpaperOrientation.entries.first { it != arrived }
        // A side left without a choice keeps the wall as it is; a pick would start writing it.
        if (currentFor(other) == null) return null
        val rotation = rotationFor(other, canPlayVideo)
        if (rotation.none { it.id != currentIdFor(other) }) return null
        return randomNext(other, rotation, random)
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
