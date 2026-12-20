package com.openvuture.palvera.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.asImageBitmap
import com.openvuture.palvera.R
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.data.SlideshowTrigger
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperKind
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.launcher.DefaultWallpapers
import com.openvuture.palvera.launcher.WallpaperCandidate
import com.openvuture.palvera.launcher.WallpaperLibrary
import com.openvuture.palvera.launcher.WallpaperMedia
import com.openvuture.palvera.launcher.LiveOffResult
import com.openvuture.palvera.launcher.WallpaperRotation
import com.openvuture.palvera.launcher.WallpaperSetter
import com.openvuture.palvera.launcher.live.LiveWallpaper
import com.openvuture.palvera.launcher.live.WallpaperTransitionClock
import com.openvuture.palvera.launcher.live.fitStill
import com.openvuture.palvera.launcher.live.turnStills
import com.openvuture.palvera.ui.components.TurnBackdropPictures
import com.openvuture.palvera.ui.theme.toneOf
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Wallpaper import, fit, apply and slideshow; [report] surfaces errors from UI and alarm paths. */
class WallpaperController(
    context: Context,
    private val store: PalveraStore,
    private val scope: CoroutineScope,
    private val report: (String) -> Unit,
    /** A picture left the library; its home layout goes with it. */
    private val onRemoved: (String) -> Unit = {},
) {
    private val library = WallpaperLibrary(context)
    private val rotation = WallpaperRotation(context)
    private val setter = WallpaperSetter(context)
    private val media = WallpaperMedia(context)
    private val defaults = DefaultWallpapers(context, library)
    private val appContext = context.applicationContext

    private val _liveActive = MutableStateFlow(false)

    /** Whether Palvera's live wallpaper is the home screen's. Re-read on every visit home: it is set in the system's picker. */
    val liveActive: StateFlow<Boolean> = _liveActive.asStateFlow()

    /** The system's preview of Palvera's live wallpaper; only the user can confirm it there. */
    fun liveWallpaperIntent(): Intent = LiveWallpaper.chooserIntent(appContext)

    /** Declared before [measureTones] first runs: the scope may start it on the spot. */
    private val toneLock = Mutex()

    /** Serialises library read-modify-writes; declared before [addDefaults] runs, like [toneLock]. */
    private val libraryLock = Mutex()

    init {
        addDefaults()
        measureTones()
        scope.launch(Dispatchers.IO) { library.removeLegacyLinks() }
    }

    /** Adds each bundled wallpaper once; only a fresh install shows them (never overwrite the system's). */
    private fun addDefaults() {
        scope.launch {
            if (!withContext(Dispatchers.IO) { defaults.pending() }) return@launch
            libraryLock.withLock {
                val added = defaults.importMissing()
                if (added.isEmpty()) return@withLock
                val entries = added.map { it.entry }
                val startsOnThem = defaults.isFreshInstall()
                // The engine draws an empty orientation with the other one's picture, cropped; a new default fills it.
                val engineTakesThem = LiveWallpaper.isActive(appContext)
                // The one for the orientation the phone is in goes up on the home screen, never the lock screen.
                val upNow = entries.firstOrNull { it.orientation == rotation.orientationNow() }?.id
                persist(applyWhen = { _, _ -> upNow.takeIf { startsOnThem } }, target = WallpaperTarget.Home) { before ->
                    entries.fold(before) { wallpaper, entry ->
                        val withEntry = wallpaper.withEntry(entry)
                        val fills = (startsOnThem || engineTakesThem) && wallpaper.currentFor(entry.orientation) == null
                        if (fills) withEntry.withCurrent(entry) else withEntry
                    }
                }
                // Marked only once stored: a copy that failed is tried again next start.
                withContext(Dispatchers.IO) { defaults.markStored(added) }
            }
            measureTones()
            startEngineOnBlossom()
        }
    }

    /** Palvera's engine with no picture chosen anywhere would draw nothing, so it starts on the blossom. */
    private fun startEngineOnBlossom() {
        if (!LiveWallpaper.isActive(appContext)) return
        scope.launch {
            libraryLock.withLock {
                val blossomIds = withContext(Dispatchers.IO) { defaults.blossomIds() }
                // Runs on every visit home; a needless write would restart the activity's readers.
                val now = store.settings.first().wallpaper
                val chosen = WallpaperOrientation.entries.any { now.currentFor(it) != null }
                if (chosen || now.entries.none { it.id in blossomIds }) return@withLock
                persist { wallpaper ->
                    val bare = WallpaperOrientation.entries.all { wallpaper.currentFor(it) == null }
                    val blossoms = wallpaper.entries.filter { it.id in blossomIds }
                    if (bare) blossoms.fold(wallpaper) { settings, blossom -> settings.withCurrent(blossom) } else wallpaper
                }
            }
        }
    }

    /** Measures missing entry tones off the main thread; results merge into what is stored then. */
    private fun measureTones() {
        scope.launch {
            // One run and one write: each write re-sorts an open picker and recomposes settings readers.
            toneLock.withLock {
                val missing = store.settings.first().wallpaper.entries.filter { it.tone == null }
                if (missing.isEmpty()) return@withLock
                val tones = withContext(Dispatchers.Default) {
                    missing.mapNotNull { entry ->
                        val small = library.load(entry.id, TONE_EDGE) ?: return@mapNotNull null
                        val pixels = IntArray(small.width * small.height)
                        small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
                        small.recycle()
                        entry.id to toneOf(pixels)
                    }
                }
                if (tones.isEmpty()) return@withLock
                store.updateSettings { settings ->
                    settings.copy(wallpaper = tones.fold(settings.wallpaper) { wallpaper, (id, tone) -> wallpaper.withTone(id, tone) })
                }
            }
        }
    }


    /** Imports are independent: a broken file costs only itself. The library has no cap. */
    private val _sorting = MutableStateFlow<List<WallpaperCandidate>>(emptyList())

    /** Picked files waiting for the user to say which orientation each one is for. */
    val sorting: StateFlow<List<WallpaperCandidate>> = _sorting.asStateFlow()

    /** Probes each file's type and shape, then asks; files neither picture nor MP4/WebM are reported. */
    fun sort(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val candidates = withContext(Dispatchers.IO) { uris.mapNotNull(media::inspect) }
            if (candidates.size < uris.size) report(appContext.getString(R.string.wallpaper_only_pictures_and_videos))
            _sorting.value = candidates
        }
    }

    /** Picked from one orientation's gallery: every file joins that library, no sort dialog. */
    fun addFor(uris: List<Uri>, orientation: WallpaperOrientation) {
        if (uris.isEmpty()) return
        scope.launch {
            val candidates = withContext(Dispatchers.IO) { uris.mapNotNull(media::inspect) }
            if (candidates.size < uris.size) report(appContext.getString(R.string.wallpaper_only_pictures_and_videos))
            add(candidates.map { it to orientation })
        }
    }

    /** The sort dialog closed: [sorted] is empty when it was cancelled. */
    fun finishSorting(sorted: List<Pair<WallpaperCandidate, WallpaperOrientation>>) {
        _sorting.value = emptyList()
        add(sorted)
    }

    /** A picked file's still for the sort dialog. Not for the main thread. */
    suspend fun preview(candidate: WallpaperCandidate, longestEdge: Int): Bitmap? =
        withContext(Dispatchers.IO) { media.preview(candidate, longestEdge) }

    private fun add(sorted: List<Pair<WallpaperCandidate, WallpaperOrientation>>) {
        if (sorted.isEmpty()) return

        scope.launch {
            val imported = libraryLock.withLock {
                importPicked(sorted).also { entries ->
                    // Import only adds; Set puts a picture up and reports it.
                    if (entries.isNotEmpty()) persist { before -> entries.fold(before) { wallpaper, entry -> wallpaper.withEntry(entry) } }
                }
            }
            if (imported.isEmpty()) report(appContext.getString(R.string.wallpaper_none_readable)) else measureTones()
        }
    }

    private suspend fun importPicked(sorted: List<Pair<WallpaperCandidate, WallpaperOrientation>>): List<WallpaperEntry> =
        sorted.mapNotNull { (candidate, orientation) ->
            val id = when (candidate.kind) {
                WallpaperKind.Live -> library.importVideo(candidate.uri, candidate.extension)
                WallpaperKind.Static -> library.import(candidate.uri)
            } ?: return@mapNotNull null
            WallpaperEntry(id, orientation = orientation, kind = candidate.kind, depth = candidate.kind == WallpaperKind.Static)
        }

    /** Re-reads whether Palvera's live wallpaper is up; it is set in the system's picker, so on every visit home. */
    fun refreshLiveActive() {
        _liveActive.value = LiveWallpaper.isActive(appContext)
        startEngineOnBlossom()
    }

    /** Turns Palvera's live wallpaper off the only way an app can: by putting a still on the home screen. */
    fun turnOffLive() {
        scope.launch {
            when (rotation.replaceLiveWithStill(System.currentTimeMillis())) {
                LiveOffResult.Done -> Unit
                LiveOffResult.NoStill -> report(appContext.getString(R.string.wallpaper_live_off_needs_still))
                LiveOffResult.WriteFailed -> report(appContext.getString(R.string.wallpaper_live_off_failed))
            }
            refreshLiveActive()
        }
    }

    /** Another picture of the kind up now; set like a pick, so one of the chosen transitions plays. */
    fun showRandom() {
        scope.launch {
            val wallpaper = store.settings.first().wallpaper
            val next = wallpaper.randomOfSameKind(rotation.orientationNow())
            if (next == null) {
                report(appContext.getString(R.string.wallpaper_random_none))
                return@launch
            }
            // A gesture acts on the home screen; it never rewrites where the slideshow and the deck put pictures.
            set(next.id, if (wallpaper.target == WallpaperTarget.Lock) WallpaperTarget.Home else wallpaper.target, rememberTarget = false)
        }
    }

    /** Puts [id] up on [target]; success is silent, only failures or a deferred orientation are said. */
    fun set(id: String, target: WallpaperTarget, rememberTarget: Boolean = true) {
        scope.launch {
            // The widgets step aside now, before the new picture's layout is stored under them.
            val ticket = if (changesHomeNow(id, target)) WallpaperTransitionClock.announce(id) else null
            var awaited = false
            val applied = try {
                persist(applyWhen = { _, _ -> id }, target = target) { if (rememberTarget) it.copy(target = target) else it }.also {
                    if (ticket != null) awaitChangeDrawn(ticket, it)
                    awaited = true
                }
            } finally {
                // Cancelled before the timeout was set up: nothing else would ever let it go.
                if (ticket != null && !awaited) WallpaperTransitionClock.giveUp(ticket)
            }
            if (!applied) return@launch
            // A picture for the other orientation is only chosen now; nothing visible changed yet.
            val entry = store.settings.first().wallpaper.entries.firstOrNull { it.id == id }
            val waits = entry != null && target != WallpaperTarget.Lock && !LiveWallpaper.isActive(appContext) &&
                entry.orientation != rotation.orientationNow()
            if (waits) {
                val message = when (entry?.orientation) {
                    WallpaperOrientation.Landscape -> R.string.wallpaper_waits_for_landscape
                    else -> R.string.wallpaper_waits_for_portrait
                }
                report(appContext.getString(message))
            }
        }
    }

    /** False for a re-pick or the other orientation: nothing would redraw and end the change. */
    private suspend fun changesHomeNow(id: String, target: WallpaperTarget): Boolean {
        if (target == WallpaperTarget.Lock) return false
        val wallpaper = store.settings.first().wallpaper
        val orientation = rotation.orientationNow()
        val entry = wallpaper.entries.firstOrNull { it.id == id } ?: return false
        return entry.orientation == orientation && wallpaper.currentFor(orientation)?.id != id
    }

    /** Only the live engine reports drawn; it gets [CHANGE_TIMEOUT_MS] so widgets never stay hidden. */
    private fun awaitChangeDrawn(ticket: Int, applied: Boolean) {
        if (!applied || !LiveWallpaper.isActive(appContext)) {
            WallpaperTransitionClock.giveUp(ticket)
            return
        }
        scope.launch {
            delay(CHANGE_TIMEOUT_MS)
            WallpaperTransitionClock.giveUp(ticket)
        }
    }

    /** Stores a new fitting, and redraws only when it is the picture on the home screen. */
    fun refit(entry: WallpaperEntry) = scope.launch {
        persist(applyWhen = { before, _ -> entry.id.takeIf { it == before.homeEntryId } }, target = WallpaperTarget.Home) { it.withEntry(entry) }
    }

    /** With the live wallpaper up only the shown id is recorded; otherwise the choice is written. Then the next turn's picture is picked. */
    fun onOrientationChanged() {
        scope.launch {
            if (!LiveWallpaper.isActive(appContext)) {
                rotation.applyForOrientation(System.currentTimeMillis())
                rotation.pickForNextTurn()
                return@launch
            }
            val wallId = withContext(Dispatchers.IO) { setter.homeWallpaperId() }
            store.updateSettings { settings ->
                val wallpaper = settings.wallpaper
                val showing = wallpaper.currentFor(rotation.orientationNow())
                    ?: WallpaperOrientation.entries.firstNotNullOfOrNull(wallpaper::currentFor)
                val updated = wallpaper.copy(
                    homeEntryId = showing?.id ?: wallpaper.homeEntryId,
                    homeWallpaperId = wallId ?: wallpaper.homeWallpaperId,
                )
                if (updated == wallpaper) settings else settings.copy(wallpaper = updated)
            }
            rotation.pickForNextTurn()
        }
    }

    /** Runs [block] while no picture is being added or deleted; a settings import swaps the files in it. */
    suspend fun <T> whileLibraryLocked(block: suspend () -> T): T = libraryLock.withLock { block() }

    /** Deletes a picture from the library, with its files and its home layout. */
    fun delete(id: String) {
        scope.launch { libraryLock.withLock { removeNow(id) } }
    }

    private suspend fun removeNow(id: String) {
        // Redraw only if the removed picture was showing and another of its orientation exists.
        persist(
            applyWhen = { before, after ->
                val gone = before.entries.firstOrNull { it.id == id }
                gone?.let { after.currentIdFor(it.orientation) }?.takeIf { before.homeEntryId == id }
            },
            target = WallpaperTarget.Home,
        ) { it.without(id) }
        withContext(Dispatchers.IO) { library.delete(id) }
        onRemoved(id)
    }

    /** Every slideshow setting goes through here, so the alarm can never drift out of step. */
    fun update(edit: (WallpaperSettings) -> WallpaperSettings) {
        scope.launch { persist(edit = edit) }
    }

    /** Reads the store, not the UI snapshot: on a cold start the snapshot still says slideshow off. */
    fun onHomeVisible() {
        scope.launch {
            val wallpaper = store.settings.first().wallpaper

            // Reschedule here too: boot broadcasts can be delayed, dropped, or blocked after a force-stop.
            rotation.reschedule(wallpaper)

            val now = System.currentTimeMillis()
            when (wallpaper.trigger) {
                // Setting a wallpaper restarts the activity; that self-inflicted return is not a visit.
                SlideshowTrigger.OnHomeReturn ->
                    if (wallpaper.shouldAdvanceOnReturn(now, SELF_RESTART_WINDOW_MS)) {
                        rotation.advance(now)
                    }

                SlideshowTrigger.Interval -> rotation.advanceIfDue(now)
                SlideshowTrigger.Off -> Unit
            }
        }
    }

    /** A stored picture, for the library grid and the fitting preview. Not for the main thread. */
    suspend fun thumbnail(id: String, longestEdge: Int): Bitmap? = library.load(id, longestEdge)

    /** The two stills an overlay turn crosses ([turnStills]); their ids key [turnBackdrop]. */
    fun turnBackdropStills(wallpaper: WallpaperSettings): Pair<WallpaperEntry, WallpaperEntry>? = turnStills(wallpaper)

    /** [stills] fitted like the live wallpaper, shrunk by [shrink]; null if unreadable. Not on main. */
    suspend fun turnBackdrop(stills: Pair<WallpaperEntry, WallpaperEntry>, shortSide: Int, longSide: Int, shrink: Int): TurnBackdropPictures? {
        val (short, long) = maxOf(1, shortSide / shrink) to maxOf(1, longSide / shrink)
        return try {
            val portrait = fitStill(library, setter, stills.first, short, long) ?: return null
            val landscape = fitStill(library, setter, stills.second, long, short) ?: return null
            TurnBackdropPictures(portrait.asImageBitmap(), landscape.asImageBitmap())
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "turn backdrop: no memory to fit ${stills.first.id} and ${stills.second.id} at ${short}x$long", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "turn backdrop: cannot fit ${stills.first.id} and ${stills.second.id} at ${short}x$long", e)
            null
        }
    }

    /** A live wallpaper's video in the library, for the deck to play. Null when it is missing. */
    suspend fun videoFile(id: String): File? = withContext(Dispatchers.IO) { library.videoFileFor(id) }

    /** The picture's file name from its import, or null for older pictures. Reads a small file. */
    suspend fun nameOf(id: String): String? = withContext(Dispatchers.IO) { library.nameOf(id) }

    /** The shape a fitting preview has to be for [orientation], so what it shows is what will be applied. */
    fun canvasFor(orientation: WallpaperOrientation): Pair<Int, Int> = setter.canvasFor(orientation)

    /** [edit] runs in one store edit, so a second change cannot start from the same base and undo it. */
    private suspend fun persist(
        applyWhen: (before: WallpaperSettings, after: WallpaperSettings) -> String? = { _, _ -> null },
        target: WallpaperTarget? = null,
        edit: (WallpaperSettings) -> WallpaperSettings,
    ): Boolean {
        var started = WallpaperSettings()
        var applyId: String? = null
        store.updateSettings { settings ->
            started = startClock(edit(settings.wallpaper))
            applyId = applyWhen(settings.wallpaper, started)
            settings.copy(wallpaper = started)
        }
        rotation.reschedule(started)

        val id = applyId ?: return false
        if (!rotation.applyEntry(id, System.currentTimeMillis(), target)) {
            val isVideo = started.entries.firstOrNull { it.id == id }?.isVideo == true
            report(
                when {
                    !isVideo -> appContext.getString(R.string.wallpaper_could_not_set)
                    LiveWallpaper.isActive(appContext) -> appContext.getString(R.string.wallpaper_video_home_only)
                    else -> appContext.getString(R.string.wallpaper_video_needs_live)
                },
            )
            return false
        }
        return true
    }

    private companion object {
        /** Home returns within this after a change are our own activity restart, not a visit. */
        const val SELF_RESTART_WINDOW_MS = 3_000L

        /** Fallback only, for an engine that never draws the pick (surface gone). */
        const val CHANGE_TIMEOUT_MS = 8_000L
    }

    /** Starts the clock at switch-on: from epoch zero every interval reads as overdue at once. */
    private fun startClock(wallpaper: WallpaperSettings): WallpaperSettings =
        if (wallpaper.trigger != SlideshowTrigger.Off && wallpaper.lastChangedAt == 0L) {
            wallpaper.copy(lastChangedAt = System.currentTimeMillis())
        } else {
            wallpaper
        }
}

/** The long side of the copy a picture's tone is measured from: enough to average, cheap to decode. */
private const val TONE_EDGE = 48

private const val TAG = "PalveraWallpapers"
