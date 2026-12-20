package com.openvuture.palvera.launcher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.data.SlideshowTrigger
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.launcher.live.LiveWallpaper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Built from a Context for the alarm receiver; applies first, records only on success. */
class WallpaperRotation(private val context: Context) {

    private val store = PalveraStore(context)
    private val library = WallpaperLibrary(context)
    private val setter = WallpaperSetter(context)

    /** The way the screen is turned now, read from the shape a wallpaper is drawn at. */
    fun orientationNow(): WallpaperOrientation = setter.canvasSize().let { (width, height) -> WallpaperOrientation.of(width, height) }

    /** The picture may belong to the orientation the screen is not in. */
    suspend fun applyEntry(id: String, now: Long, target: WallpaperTarget? = null): Boolean = APPLYING.withLock {
        val settings = store.settings.first().wallpaper
        val entry = settings.entries.firstOrNull { it.id == id } ?: return@withLock false
        apply(entry, now, target ?: settings.target)
    }

    /** Without a choice for this orientation the wall is left with the system's wallpaper. */
    suspend fun applyForOrientation(now: Long): Boolean = APPLYING.withLock {
        val wallpaper = store.settings.first().wallpaper
        val entry = wallpaper.currentFor(orientationNow()) ?: return@withLock false
        // Already up: called on every visit home, and a write would restart the activity for nothing.
        if (entry.id == wallpaper.homeEntryId) return@withLock false
        apply(entry, now, WallpaperTarget.Home)
    }

    /** Only recorded, never written: the picked picture belongs to the side the screen is not on. */
    suspend fun pickForNextTurn(): Unit = APPLYING.withLock {
        val arrived = orientationNow()
        // A wallpaper write relaunches the activity, which reports the same turn again; a second pick could undo the first.
        val before = pickedAfter
        pickedAfter = arrived
        // The first call after a process start is a visit home, not a turn: it only notes where the screen stands.
        if (before == null || arrived == before) return@withLock
        val canPlayVideo = LiveWallpaper.isActive(context)
        store.updateSettings { settings ->
            settings.wallpaper.pickedForNextTurn(arrived, canPlayVideo)?.let { settings.copy(wallpaper = it) } ?: settings
        }
    }

    /** Writing stills is what ends a live wallpaper: on the home screen, and on the lock screen where it runs too. */
    suspend fun replaceLiveWithStill(now: Long): LiveOffResult = APPLYING.withLock {
        val wallpaper = store.settings.first().wallpaper
        val orientation = orientationNow()
        val candidates = stillsFirstFor(wallpaper, orientation)
        if (candidates.isEmpty()) return@withLock LiveOffResult.NoStill
        // A missing file drops its entry in writeBitmap; the next still takes its place.
        val homeStill = candidates.firstOrNull { writeBitmap(it, WallpaperTarget.Home) } ?: return@withLock LiveOffResult.WriteFailed
        if (LiveWallpaper.isOnLock(context)) {
            val lockOrientation = setter.naturalOrientation()
            val lockCanvas = setter.canvasFor(lockOrientation)
            val written = stillsFirstFor(store.settings.first().wallpaper, lockOrientation).any { writeBitmap(it, WallpaperTarget.Lock, lockCanvas) }
            if (!written) return@withLock LiveOffResult.WriteFailed
        }
        val homeId = setter.homeWallpaperId() ?: WallpaperSettings.NO_WALLPAPER_ID
        store.updateSettings { it.copy(wallpaper = it.wallpaper.recordApplied(homeStill, WallpaperTarget.Home, now, homeId)) }
        LiveOffResult.Done
    }

    /** The choice for [orientation] if it is a still, then its other stills, then the other orientation's. */
    private fun stillsFirstFor(wallpaper: WallpaperSettings, orientation: WallpaperOrientation): List<WallpaperEntry> {
        val own = wallpaper.entriesFor(orientation).filter { !it.isVideo }
        val current = wallpaper.currentFor(orientation)?.takeUnless { it.isVideo }
        val others = wallpaper.entries.filter { !it.isVideo && it.orientation != orientation }
        return (listOfNotNull(current) + own + others).distinctBy { it.id }
    }

    /** No-op without a next picture: a redraw costs a wallpaper write and a palette recalculation. */
    suspend fun advance(now: Long): Boolean = APPLYING.withLock { advanceLocked(now) }

    private suspend fun advanceLocked(now: Long): Boolean {
        val settings = store.settings.first().wallpaper
        val orientation = orientationNow()
        val advanced = settings.advanced(orientation, canPlayVideo = LiveWallpaper.isActive(context))
        val entry = advanced.currentFor(orientation) ?: return false
        if (entry.id == settings.currentIdFor(orientation)) return false

        return apply(entry, now, settings.target)
    }

    /** Called when the launcher comes back. */
    suspend fun advanceIfDue(now: Long): Boolean = APPLYING.withLock {
        if (store.settings.first().wallpaper.isDue(now)) advanceLocked(now) else false
    }

    /** Home only takes it if live or same orientation; lock always shows the natural orientation. */
    private suspend fun apply(entry: WallpaperEntry, now: Long, target: WallpaperTarget): Boolean {
        val live = LiveWallpaper.isActive(context)
        if (entry.isVideo && !live) return false

        val homeTaken = target != WallpaperTarget.Lock && (live || entry.orientation == orientationNow())
        // A picture of the other orientation would be fitted to the wrong shape.
        val homeBitmap = homeTaken && !live && !entry.isVideo
        val lockOrientation = setter.naturalOrientation()
        val lockEntry = when {
            target == WallpaperTarget.Home -> null
            entry.orientation == lockOrientation && !entry.isVideo -> entry
            else -> store.settings.first().wallpaper.currentFor(lockOrientation)?.takeUnless { it.isVideo }
        }
        if (target == WallpaperTarget.Lock && lockEntry == null) return false
        if (homeBitmap && !writeBitmap(entry, WallpaperTarget.Home)) return false
        if (lockEntry != null && !writeBitmap(lockEntry, WallpaperTarget.Lock, setter.canvasFor(lockOrientation))) return false

        // Recorded only on success and against the current store, so concurrent additions survive.
        val homeId = setter.homeWallpaperId() ?: WallpaperSettings.NO_WALLPAPER_ID
        val recordedAs = if (homeTaken) WallpaperTarget.Home else WallpaperTarget.Lock
        store.updateSettings { it.copy(wallpaper = it.wallpaper.recordApplied(entry, recordedAs, now, homeId)) }
        return true
    }

    private suspend fun writeBitmap(
        entry: WallpaperEntry,
        target: WallpaperTarget,
        canvas: Pair<Int, Int> = setter.canvasSize(),
    ): Boolean {
        val (width, height) = canvas
        val source = library.loadFor(entry, width, height)

        if (source == null) {
            // Drop a missing file, or the slideshow stops on it every time round.
            Log.w(TAG, "the picture ${entry.id} is gone, dropping it from the library")
            store.updateSettings { it.copy(wallpaper = it.wallpaper.without(entry.id)) }
            return false
        }

        return try {
            setter.apply(source, entry, target, canvas)
        } finally {
            source.recycle()
        }
    }

    /** Inexact on purpose: exact alarms drain battery and need SCHEDULE_EXACT_ALARM from Android 12. */
    fun reschedule(settings: WallpaperSettings, now: Long = System.currentTimeMillis()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = alarmIntent(context)

        if (settings.trigger != SlideshowTrigger.Interval || !settings.isSlideshow) {
            alarms.cancel(pending)
            return
        }

        alarms.setInexactRepeating(
            AlarmManager.RTC,
            settings.nextAlarmAt(now, MIN_LEAD_MS),
            settings.interval.millis,
            pending,
        )
    }

    companion object {
        private const val TAG = "WallpaperRotation"

        /** One write at a time: racing writes left the wall and the store disagreeing. */
        private val APPLYING = Mutex()

        /** The orientation the last turn pick was made in; process-wide, since the activity is relaunched mid-turn. */
        private var pickedAfter: WallpaperOrientation? = null

        /** An overdue alarm could fire inside the same rescheduling that just applied a picture. */
        private const val MIN_LEAD_MS = 5_000L

        const val ACTION_ADVANCE = "com.openvuture.palvera.ADVANCE_WALLPAPER"

        /** FLAG_IMMUTABLE: nothing may add extras, and Android 12 requires it. */
        fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WallpaperAlarmReceiver::class.java).setAction(ACTION_ADVANCE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        private const val REQUEST_CODE = 0x5741
    }
}

enum class LiveOffResult { Done, NoStill, WriteFailed }
