package com.openvuture.palvera.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.launcher.WallpaperSetter
import com.openvuture.palvera.launcher.depth.Cutout
import com.openvuture.palvera.launcher.depth.PreparingNotice
import com.openvuture.palvera.launcher.depth.SubjectSegmenter
import com.openvuture.palvera.launcher.live.TurnAngle
import com.openvuture.palvera.launcher.live.WallpaperTransitionClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DepthState {
    data object Off : DepthState

    data object Working : DepthState

    data class Ready(val cutout: ImageBitmap, val background: ImageBitmap) : DepthState

    data object NoSubject : DepthState

    /** The wallpaper on the wall was not put there by Palvera, so its subject is unknown. */
    data object NotOurs : DepthState

    data class Failed(@StringRes val reason: Int) : DepthState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DepthController(context: Context, store: PalveraStore, scope: CoroutineScope) {

    private val segmenter = SubjectSegmenter(context)
    private val preparingNotice = PreparingNotice(context)
    private val setter = WallpaperSetter(context)

    private val _state = MutableStateFlow<DepthState>(DepthState.Off)
    val state: StateFlow<DepthState> = _state.asStateFlow()

    /** [state], but Off during a live outline or under an overlay, where it would cover or misalign. */
    val onScreen: StateFlow<DepthState> = combine(state, WallpaperTransitionClock.running, TurnAngle.openSheets) { depth, running, sheets ->
        // Off from an overlay's first frame: switching later flashed the sharp picture before the blur.
        if (running || sheets.isNotEmpty()) DepthState.Off else depth
    }.stateIn(scope, SharingStarted.Eagerly, DepthState.Off)

    /** Bumped to look again: on coming home, and for a forced recompute. */
    private val requests = MutableStateFlow(Request())
    private var servedRecompute = -1

    /** Last cutout per orientation, so turning decodes nothing; dropped when the effect is off. */
    private val ready = LinkedHashMap<WallpaperEntry, DepthState.Ready>()

    /** The picture the shown state belongs to; a different one, or a recompute, runs again. */
    private var served: WallpaperEntry? = null

    // Initialised before init: Main.immediate may collect inside init, and resolve() reads these.
    init {
        scope.launch {
            store.settings
                .map { Wanted.of(it.wallpaper) }
                .distinctUntilChanged()
                .combine(requests) { wanted, request -> wanted to request }
                .collectLatest { (wanted, request) ->
                    // A recompute is asked for once; a later settings change must not redo it.
                    val recompute = request.recompute && request.serial != servedRecompute
                    if (recompute) servedRecompute = request.serial
                    resolve(wanted, recompute)
                }
        }
        // Find every picture's subject on import, so switching later only cuts it out.
        scope.launch {
            store.settings
                // Every still, and with the outline on every video's first frame: its outline needs maps too.
                .map { Prepared(it.wallpaper.depthEffect, it.wallpaper.outline, it.wallpaper.entries.filter { entry -> !entry.isVideo || it.wallpaper.outline }) }
                .distinctUntilChanged()
                .collectLatest { (depth, outline, entries) ->
                    // With the outline off its maps are dead weight, also while the depth effect stays on.
                    if (!outline) segmenter.clearOutlineMaps()
                    if (!depth && !outline) {
                        // A run cut off by the process dying never reached its finally.
                        preparingNotice.clear()
                        return@collectLatest
                    }
                    try {
                        segmenter.prepare(entries, withMaps = outline) { done, total ->
                            if (done < total) preparingNotice.show(done, total) else preparingNotice.clear()
                        }
                    } finally {
                        // Also when a newer settings change restarts the run: that run shows its own count.
                        preparingNotice.clear()
                    }
                }
        }
    }

    /** The home screen came back; someone may have changed the wallpaper meanwhile. */
    fun onHomeVisible() {
        requests.value = requests.value.next(recompute = false)
    }

    fun recompute() {
        requests.value = requests.value.next(recompute = true)
    }

    private suspend fun resolve(wanted: Wanted, recompute: Boolean) {
        val entry = wanted.entry
        if (!wanted.enabled) {
            served = null
            ready.clear()
            _state.value = DepthState.Off
            // Switched off: the stored cutout is a full-screen picture nobody will look at.
            if (wanted.outline) segmenter.clearCutouts() else segmenter.clear()
            return
        }
        if (entry == null) {
            served = null
            _state.value = DepthState.Off
            return
        }
        // A picture of the other orientation kept after a turn: its cutout would not line up.
        val (width, height) = setter.canvasSize()
        if (entry.orientation != WallpaperOrientation.of(width, height)) {
            served = null
            _state.value = DepthState.Off
            return
        }
        // An id the platform will not give is not evidence of a stranger's wallpaper.
        val onWall = setter.homeWallpaperId()
        if (onWall != null && onWall != wanted.homeWallpaperId) {
            _state.value = DepthState.NotOurs
            return
        }

        // Same picture on return keeps its cutout: re-reading the PNG made it blink.
        val current = _state.value
        if (!recompute && served == entry && (current is DepthState.Ready || current == DepthState.NoSubject)) return
        // Cutout still cached after a turn: shown with the first frame, before the widgets return.
        val kept = ready[entry]
        if (!recompute && kept != null) {
            _state.value = kept
            served = entry
            return
        }

        // Working first, so the old picture's cutout cannot come back while this waits.
        _state.value = DepthState.Working
        // Wait for the change to finish: decoding beside the outline costs it frames.
        WallpaperTransitionClock.running.first { !it }
        _state.value = when (val cutout = segmenter.cutoutFor(entry, recompute)) {
            is Cutout.Ready -> DepthState.Ready(cutout.bitmap.asImageBitmap(), cutout.background.asImageBitmap()).also { keep(entry, it) }
            Cutout.NoSubject -> DepthState.NoSubject
            is Cutout.Failed -> DepthState.Failed(cutout.reason)
        }
        served = entry
    }

    private fun keep(entry: WallpaperEntry, cutout: DepthState.Ready) {
        ready.remove(entry)
        ready[entry] = cutout
        while (ready.size > KEPT_CUTOUTS) ready.remove(ready.keys.first())
    }

    /** Only what decides the cutout, so a slideshow setting changing does not start the model. */
    private data class Wanted(val enabled: Boolean, val outline: Boolean, val entry: WallpaperEntry?, val homeWallpaperId: Int) {
        companion object {
            fun of(wallpaper: WallpaperSettings) =
                // A video is never cut out: its subject moves every frame.
                Wanted(wallpaper.depthEffect, wallpaper.outline, wallpaper.onHome?.takeIf { !it.isVideo }, wallpaper.homeWallpaperId)
        }
    }

    private companion object {
        const val KEPT_CUTOUTS = 2
    }

    private data class Prepared(val depth: Boolean, val outline: Boolean, val entries: List<WallpaperEntry>)

    private data class Request(val serial: Int = 0, val recompute: Boolean = false) {
        fun next(recompute: Boolean) = Request(serial + 1, recompute)
    }
}
