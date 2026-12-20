package com.openvuture.palvera.launcher.live

import android.app.WallpaperColors
import android.graphics.Bitmap
import android.graphics.Point
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceHolder
import android.view.WindowManager
import com.openvuture.palvera.R
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.TransitionEffect
import com.openvuture.palvera.data.TransitionRoll
import com.openvuture.palvera.data.TransitionSpeed
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.data.cropWindow
import com.openvuture.palvera.launcher.MeasuredWallpaper
import com.openvuture.palvera.launcher.WallpaperLibrary
import com.openvuture.palvera.launcher.WallpaperSetter
import com.openvuture.palvera.launcher.averageColourOf
import com.openvuture.palvera.launcher.depth.OutlineMapFiles
import com.openvuture.palvera.launcher.depth.SubjectSegmenter
import com.openvuture.palvera.launcher.outline.outlineInk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.abs

/** Turning swaps the picture in the same frame; fitted by WallpaperSetter.render for the cutout. */
class PalveraWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = PalveraEngine()

    private inner class PalveraEngine : Engine() {
        private val thread = HandlerThread("PalveraWallpaper").apply { start() }
        private val handler = Handler(thread.looper)

        /** Everything below runs on [thread], where the EGL context is current. */
        private val scope = CoroutineScope(SupervisorJob() + handler.asCoroutineDispatcher())
        private val store = PalveraStore(applicationContext)
        private val library = WallpaperLibrary(applicationContext)
        private val setter = WallpaperSetter(applicationContext)
        private val segmenter = SubjectSegmenter(applicationContext)
        private val turnPictures = TurnPictures(library, setter)
        private var turnReady = false

        /** One load of the turn pictures at a time, so a late one cannot put back an older pair. */
        private val turnLoad = Mutex()
        private var turnReload: Job? = null

        /** Hidden long enough: the turn pictures leave the GPU; showing the home screen loads them again. */
        private val releaseTurnPictures = Runnable {
            val canvas = gl ?: return@Runnable
            if (isVisible) return@Runnable
            turnReady = false
            turn.setState(ready = false, visible = false)
            turnPictures.release(canvas)
        }
        private val turn = TurnTransition(applicationContext, handler, object : TurnTransition.Host {
            override fun canvas(): WallpaperGl? = gl
            override fun mayTurn(): Boolean = isVisible && !isPreview && !changePlaying
            override fun turnBegins() {
                turnOnSurface = true
                freezeVideoForTurn()
            }
            override fun turnEnded() {
                turnOnSurface = false
                val size = surfaceSize.value ?: return
                video?.resumeAfterTurn(size.width, size.height)
            }
            override fun isPreview(): Boolean = isPreview
            override fun surfaceSize(): Pair<Int, Int>? = surfaceSize.value?.let { it.width to it.height }
            override fun displayRotation(): Int? = currentDisplayRotation()
            override fun isNaturallyPortrait(): Boolean? = displayNaturallyPortrait()
        })

        /** The change shaders, read once per engine. */
        private var shaderSources = ChangeShaderSources(null, null, null)
        private val glyphFace by lazy { resources.getFont(R.font.space_mono) }

        private val visibleNow = MutableStateFlow(false)

        /** The surface's size, with a count of how often it was changed or asked to be redrawn. */
        private val surfaceSize = MutableStateFlow<SurfaceSize?>(null)
        private var gl: WallpaperGl? = null
        private var video: VideoPlayback? = null
        private var shown: Shown? = null

        /** A turned frame is on the surface: a video drawn now would flicker against it. */
        private var turnOnSurface = false

        /** The video's crop for each turn picture it plays in, so a turn can start on the frame on screen. */
        private var turnVideoFrames: TurnVideoFrames? = null

        /** Pixel sends same-size changes and redraws after a change that would cancel a running change. */
        @Volatile private var changePlaying = false
        private var colours: WallpaperColors? = null
        private var colouredId: String? = null
        private val colourCache = WallpaperColourCache(library)

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            shaderSources = ChangeShaderSources(
                outline = readShader(OutlineProgram.FRAGMENT_ASSET),
                change = readShader(ChangeProgram.FRAGMENT_ASSET),
                ascii = readShader(AsciiProgram.FRAGMENT_ASSET),
            )
            scope.launch {
                combine(
                    store.settings.map { it.wallpaper }.distinctUntilChanged(),
                    surfaceSize.filterNotNull(),
                ) { wallpaper, size -> Target(entryFor(wallpaper, size), size) }
                    // A write that leaves the picture alone must not cut a running change short.
                    .distinctUntilChanged()
                    .collectLatest(::show)
            }
            // A turn pick changes only the hidden side, which leaves the shown target alone.
            scope.launch {
                store.settings.map { turnStills(it.wallpaper) }
                    .distinctUntilChanged()
                    .collect { reloadTurn(withColours = true) }
            }
            scope.launch {
                store.settings.map { it.wallpaper.turnSensitivity.engageDegrees }
                    .distinctUntilChanged()
                    .collect { turn.engageDegrees = it }
            }
        }

        /** A live wallpaper cannot hand the wall back to the system's picture. */
        private fun entryFor(wallpaper: WallpaperSettings, size: SurfaceSize): WallpaperEntry? =
            wallpaper.currentFor(WallpaperOrientation.of(size.width, size.height))
                ?: WallpaperOrientation.entries.firstNotNullOfOrNull(wallpaper::currentFor)

        private fun readShader(asset: String): String? = try {
            applicationContext.assets.open(asset).bufferedReader().use { it.readText() }
        } catch (e: java.io.IOException) {
            Log.w(TAG, "the shader $asset is missing from the APK", e)
            null
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            handler.post {
                gl = try {
                    WallpaperGl(holder.surface, shaderSources)
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "cannot draw the live wallpaper", e)
                    null
                }
            }
        }

        /** Every change counts: a turned surface has new buffers and the old drawing is not on them. */
        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            val current = surfaceSize.value
            val unchanged = changePlaying && current != null && current.width == width && current.height == height
            if (!unchanged) surfaceSize.value = SurfaceSize(width, height, (surfaceSize.value?.generation ?: 0) + 1)
            // After the new size is set: read before it, the turn would see no switch and miss it.
            handler.post { turn.onSurfaceChanged() }
        }

        private fun currentDisplayRotation(): Int? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                displayContext?.display?.rotation
            } else {
                @Suppress("DEPRECATION")
                (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
            }

        private fun displayNaturallyPortrait(): Boolean? {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                displayContext?.display
            } else {
                @Suppress("DEPRECATION")
                (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay
            } ?: return null
            // Two reads, not one snapshot: a switch between them would pair a new size with an old rotation.
            val size = Point()
            val rotation = display.rotation
            @Suppress("DEPRECATION") // WindowMetrics has no rotation.
            display.getRealSize(size)
            if (display.rotation != rotation) return null
            return DisplayUpright.isNaturallyPortrait(size.x, size.y, rotation)
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) {
            super.onSurfaceRedrawNeeded(holder)
            // The system shows the surface once this returns: a turned frame must be on it by then.
            if (turn.turningNow.value) {
                val drawn = CountDownLatch(1)
                val tooLate = AtomicBoolean(false)
                handler.post {
                    // Past the wait the system already shows the surface: the next vsync draws instead.
                    if (!tooLate.get()) turn.drawForNewSurface()
                    drawn.countDown()
                }
                val started = SystemClock.uptimeMillis()
                if (!drawn.await(TURN_REDRAW_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                    tooLate.set(true)
                    Log.w(TAG, "turned frame not drawn for the new surface within ${SystemClock.uptimeMillis() - started} ms")
                }
            }
            if (changePlaying) return
            surfaceSize.value?.let { surfaceSize.value = it.copy(generation = it.generation + 1) }
        }

        /** Blocks until the context is gone: the surface it draws on is gone once this returns. */
        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceSize.value = null
            val released = CountDownLatch(1)
            handler.post {
                handler.removeCallbacks(releaseTurnPictures)
                turnReload?.cancel()
                turnReady = false
                turn.setState(ready = false, visible = isVisible)
                turnPictures.forget()
                turnOnSurface = false
                stopVideo()
                gl?.release()
                gl = null
                shown = null
                released.countDown()
            }
            released.await(RELEASE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            visibleNow.value = visible
            handler.post {
                video?.let { if (visible) it.play() else it.pause() }
                // A turn is armed only while the home screen shows a turnable picture.
                turn.setState(turnReady, visible)
                // Two screen-sized textures wait for a turn only while one can come soon.
                handler.removeCallbacks(releaseTurnPictures)
                if (!visible) {
                    handler.postDelayed(releaseTurnPictures, TURN_PICTURES_IDLE_MS)
                } else if (!turnReady) {
                    reloadTurn()
                }
            }
        }

        override fun onComputeColors(): WallpaperColors? = colours

        override fun onDestroy() {
            scope.cancel()
            handler.post {
                handler.removeCallbacks(releaseTurnPictures)
                turn.release()
                stopVideo()
                gl?.release()
                gl = null
            }
            thread.quitSafely()
            super.onDestroy()
        }

        /** With no choice the last frame stays; a superseded change is settled by the newer one. */
        private suspend fun show(target: Target) {
            // A turn's picture is measured ahead: its colours go out with the switch, not a load later.
            if (target.size != shown?.size) target.entry?.let { entry -> colourCache.cached(entry.id)?.let { applyColours(entry.id, it) } }
            // Mid-turn the turn owns the surface, or a flat still flashes right before it settles.
            if (turn.turningNow.value) withTimeoutOrNull(TURN_WAIT_MS) { turn.turningNow.first { !it } }
            // Wait for the display switch, or the still goes up in the old orientation for a few frames.
            if (target.size != shown?.size) turn.awaitSwitchApplied()
            drawTarget(target)
            target.entry?.let { WallpaperTransitionClock.settle(it.id) }
            turn.redrawIfTurning()
            prepareTurn(target.size)
        }

        /** The home screen is back without turn pictures; a change running now prepares them itself. */
        private fun reloadTurn(withColours: Boolean = false) {
            val size = surfaceSize.value ?: return
            turnReload?.cancel()
            turnReload = scope.launch {
                if (changePlaying) return@launch
                loadTurn(size)
                if (withColours) measureTurnColours()
            }
        }

        /** Both orientations' pictures go on the GPU ahead of a turn, so the turn never waits for a load. */
        private suspend fun prepareTurn(size: SurfaceSize) {
            turnReload?.cancel()
            loadTurn(size)
            measureTurnColours()
        }

        /** A turn's colours go out with the switch, so both sides' stills are measured ahead. */
        private suspend fun measureTurnColours() {
            val wallpaper = store.settings.first().wallpaper
            val cache = colourCache
            val stills = WallpaperOrientation.entries.mapNotNull(wallpaper::currentFor).filter { !it.isVideo }.map { it.id }.toSet()
            cache.retain(stills)
            for (id in stills) cache.measure(id)
        }

        /** The settings are read under the lock, so the last load to finish holds the newest pair. */
        private suspend fun loadTurn(size: SurfaceSize) = turnLoad.withLock {
            val canvas = gl ?: return@withLock
            val wallpaper = store.settings.first().wallpaper
            turnReady = turnPictures.prepare(canvas, wallpaper, size.width, size.height) { canvas === gl }
            turnVideoFrames = if (turnReady) turnVideoFramesFor(wallpaper, size) else null
            turn.setState(turnReady, isVisible)
            // Loaded while hidden, e.g. by a slideshow change: the release waits its full time again.
            if (turnReady && !isVisible) {
                handler.removeCallbacks(releaseTurnPictures)
                handler.postDelayed(releaseTurnPictures, TURN_PICTURES_IDLE_MS)
            }
        }

        private suspend fun turnVideoFramesFor(wallpaper: WallpaperSettings, size: SurfaceSize): TurnVideoFrames? {
            val (upright, side) = turnStills(wallpaper) ?: return null
            if (!upright.isVideo && !side.isVideo) return null
            val shortSide = minOf(size.width, size.height)
            val longSide = maxOf(size.width, size.height)
            return TurnVideoFrames(
                portrait = if (upright.isVideo) upright.id to (videoFrameFor(upright, shortSide, longSide) ?: return null) else null,
                landscape = if (side.isVideo) side.id to (videoFrameFor(side, longSide, shortSide) ?: return null) else null,
            )
        }

        /** The playing video's frame goes into the turn pictures it plays in, and it pauses until the turn ends. */
        private fun freezeVideoForTurn() {
            val playing = video ?: return
            val frames = turnVideoFrames
            val portrait = frames?.portrait?.takeIf { it.first == playing.entryId }?.second
            val landscape = frames?.landscape?.takeIf { it.first == playing.entryId }?.second
            // The pictures now hold this frame, not the stills: the next turn loads them again.
            if (playing.freezeForTurn(portrait, landscape)) turnPictures.overwritten()
        }

        private suspend fun drawTarget(target: Target) {
            val canvas = gl ?: return
            val entry = target.entry ?: return
            val wanted = Shown(entry, target.size)
            if (wanted == shown) return
            val outgoing = shown
            Log.i(TAG, "show ${entry.id} at ${target.size}, outgoing ${outgoing?.entry?.id} at ${outgoing?.size}")
            // Read before the change settles the announcement.
            val userPicked = WallpaperTransitionClock.isAnnounced(entry.id)
            // A pick made while home is still coming back waits a moment so its change is seen; a slideshow cuts at once.
            if (userPicked && outgoing != null && outgoing.size.width == target.size.width && outgoing.size.height == target.size.height && !isVisible) {
                Log.i(TAG, "change: waiting for the wallpaper to be visible")
                withTimeoutOrNull(VISIBLE_WAIT_MS) { visibleNow.first { it } }
            }
            // The line takes the outgoing picture's colour, read before the new one's replaces it.
            val ink = outlineInk(primaryArgb())
            val mayAnimate = mayAnimate(canvas, entry, outgoing, target.size, userPicked)
            val drawn = if (entry.isVideo && !mayAnimate) {
                playVideo(canvas, entry, target.size.width, target.size.height)
            } else {
                drawChange(canvas, entry, wanted, outgoing, ink, mayAnimate, userPicked)
            }
            // Only after the change: new colours relaunch the home activity and stall the change.
            updateColours(entry)
            // Only counts what reached this surface; a replaced surface must be drawn again.
            if (drawn && canvas === gl) shown = wanted
        }

        private fun primaryArgb(): Int? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) colours?.primaryColor?.toArgb() else null

        /** Transition clock goes up before loading, or the new cutout is drawn over the old picture. */
        @Suppress("LongParameterList")
        private suspend fun drawChange(canvas: WallpaperGl, entry: WallpaperEntry, wanted: Shown, outgoing: Shown?, ink: FloatArray, mayAnimate: Boolean, userPicked: Boolean): Boolean {
            if (mayAnimate) WallpaperTransitionClock.begin()
            try {
                return loadAndDrawChange(canvas, entry, wanted, outgoing, ink, userPicked)
            } finally {
                if (mayAnimate) WallpaperTransitionClock.end()
            }
        }

        /** A video comes in as its first frame under the change and starts playing once the change ends. */
        private suspend fun loadAndDrawChange(canvas: WallpaperGl, entry: WallpaperEntry, wanted: Shown, outgoing: Shown?, ink: FloatArray, userPicked: Boolean): Boolean {
            val (width, height) = wanted.size
            val change = prepareChange(canvas, entry, outgoing, width, height, userPicked)
            if (change == null && entry.isVideo) return playVideo(canvas, entry, width, height)
            try {
                val fitted = loadFitted(entry, width, height) ?: return false
                var art: AsciiArt? = null
                try {
                    if (change is PreparedChange.Ascii) {
                        art = asciiArtFor(change.maps, fitted.picture, width, height, canvas.maxTextureSize)
                        change.maps?.recycle()
                    }
                    // Cells that could not be made leave a cut.
                    val running = if (change is PreparedChange.Ascii && art == null) null else change
                    // The surface can go while the picture is fitted; its context is released then.
                    if (canvas !== gl) return false
                    // Before the outgoing video goes: a missing file must not leave a still counted as shown.
                    val videoFile = if (entry.isVideo) library.videoFileFor(entry.id) ?: return false else null
                    val incomingFrame = fitted.videoFrame
                    if (running == null || !freezeOutgoingVideo()) {
                        stopVideo()
                        canvas.drawStill(fitted.picture, width, height)
                        if (videoFile != null && incomingFrame != null) startVideo(canvas, entry, incomingFrame, videoFile.path, held = false)
                        return true
                    }
                    stopVideo()
                    val draw = beginChange(canvas, running, fitted.picture, art, ink, width, height)
                    val incoming = if (videoFile != null && incomingFrame != null) startVideo(canvas, entry, incomingFrame, videoFile.path, held = true) else null
                    // Shown from here: the surface ends on the new picture even when the change is cut short.
                    shown = wanted
                    try {
                        playChange(canvas, running.durationMs, width, height, draw)
                    } finally {
                        // The change ended on the first frame: the video's own first frame replaces it unseen.
                        incoming?.releaseHold()
                    }
                } finally {
                    fitted.picture.recycle()
                    art?.recycle()
                }
            } finally {
                (change as? PreparedChange.Depth)?.outline?.maps?.recycle()
                (change as? PreparedChange.Ascii)?.maps?.recycle()
            }
            return true
        }

        /** Puts the new picture (and a depth change's maps) on the GPU; returns how one frame at a progress is drawn. */
        @Suppress("LongParameterList")
        private fun beginChange(canvas: WallpaperGl, change: PreparedChange, picture: Bitmap, art: AsciiArt?, ink: FloatArray, width: Int, height: Int): (Float) -> Unit =
            when (change) {
                is PreparedChange.Depth -> {
                    val outline = change.outline
                    canvas.beginOutline(picture, outline.maps.field, outline.maps.order)
                    outline.maps.recycle()
                    val plan = OutlinePlan(
                        mapWidth = outline.mapWidth,
                        mapHeight = outline.mapHeight,
                        lineWidth = LINE_WIDTH_DP * resources.displayMetrics.density,
                        ink = ink,
                        subjectX = outline.maps.centerX,
                        subjectY = outline.maps.centerY,
                        style = outline.style,
                        reveal = outline.reveal,
                        width = width,
                        height = height,
                    )
                    Log.i(TAG, "change: outline style ${plan.style}, reveal ${plan.reveal}")
                    val draw: (Float) -> Unit = { progress -> canvas.drawOutline(plan, progress) }
                    draw
                }
                is PreparedChange.Ascii -> {
                    val cells = checkNotNull(art) { "an ASCII change without its cells" }
                    canvas.beginAscii(picture, cells.cells, cells.atlas)
                    val plan = AsciiPlan(
                        mode = change.effect.shaderIndex,
                        width = width,
                        height = height,
                        levels = cells.levels,
                        centerX = change.centerX,
                        centerY = change.centerY,
                    )
                    Log.i(TAG, "change: ascii ${change.effect}")
                    val draw: (Float) -> Unit = { progress -> canvas.drawAscii(plan, progress) }
                    draw
                }
                is PreparedChange.Plain -> {
                    canvas.beginChange(picture)
                    val plan = plainChangePlan(change.effect, change.speed, width, height, ink)
                    Log.i(TAG, "change: ${change.effect}")
                    val draw: (Float) -> Unit = { progress -> canvas.drawPlainChange(plan, plan.easing.apply(progress)) }
                    draw
                }
            }

        /** The picture fitted to the surface; for a video its first frame, and the player's crop from the same decode. */
        private suspend fun loadFitted(entry: WallpaperEntry, width: Int, height: Int): Fitted? {
            val source = library.loadFor(entry, width, height) ?: return null
            return withContext(Dispatchers.Default) {
                try {
                    val videoFrame = if (entry.isVideo) {
                        VideoFrame(cropWindow(source.width, source.height, width, height, entry), source.width, source.height, width, height, averageColourOf(source))
                    } else {
                        null
                    }
                    Fitted(setter.render(source, entry, width, height), videoFrame)
                } finally {
                    source.recycle()
                }
            }
        }

        /** The cells and glyphs of an ASCII change for [picture] as drawn; null when they cannot be made. */
        @Suppress("LongParameterList")
        private suspend fun asciiArtFor(maps: OutlineMapFiles.Stored?, picture: Bitmap, width: Int, height: Int, maxTextureSize: Int): AsciiArt? {
            var built: AsciiArt? = null
            try {
                withContext(Dispatchers.Default) { built = buildAsciiArt(maps, picture, width, height, maxTextureSize) }
            } catch (e: CancellationException) {
                // Cancelled after the build finished: nobody else will recycle it.
                built?.recycle()
                throw e
            }
            return built
        }

        private fun buildAsciiArt(maps: OutlineMapFiles.Stored?, picture: Bitmap, width: Int, height: Int, maxTextureSize: Int): AsciiArt? =
            buildAsciiArt(maps?.field, picture, width, height, maxTextureSize, resources.displayMetrics.density, glyphFace)

        /** True when there is no video going out, or its frame now stands in the still a change starts from. */
        private fun freezeOutgoingVideo(): Boolean = video?.freeze() ?: true

        /** Null for a plain cut: whatever [changeBlocker] refuses, or a rolled cut. */
        private suspend fun prepareChange(canvas: WallpaperGl, entry: WallpaperEntry, outgoing: Shown?, width: Int, height: Int, userPicked: Boolean): PreparedChange? {
            // Read once in drawTarget: the announcement may be given up while the picture loads.
            if (!mayAnimate(canvas, entry, outgoing, SurfaceSize(width, height, 0), userPicked)) return null
            val settings = store.settings.first().wallpaper
            val transitions = settings.transitions
            val maps = if (settings.outline && canvas.canOutline) subjectMapsFor(entry, width, height) else null
            val roll = transitions.roll(plainReady = canvas.canAnimatePlain, subjectReady = maps != null, asciiReady = canvas.canAscii)
            if (roll is TransitionRoll.Plain) maps?.recycle()
            return when (roll) {
                is TransitionRoll.Depth -> PreparedChange.Depth(Outline(checkNotNull(maps), roll.style, roll.reveal), ChangeTiming.depthMs(transitions.speed))
                is TransitionRoll.Ascii -> PreparedChange.Ascii(roll.effect, maps, ChangeTiming.asciiMs(roll.effect, transitions.speed))
                is TransitionRoll.Plain -> if (roll.effect == TransitionEffect.Cut) {
                    Log.i(TAG, "change: plain cut to ${entry.id}, rolled")
                    null
                } else {
                    PreparedChange.Plain(roll.effect, transitions.speed, ChangeTiming.plainMs(roll.effect, transitions.speed))
                }
            }
        }

        /** The picture's subject maps when they exist and fit the surface's shape; null rolls without depth. */
        private suspend fun subjectMapsFor(entry: WallpaperEntry, width: Int, height: Int): OutlineMapFiles.Stored? {
            val maps = segmenter.mapsFor(entry) ?: run {
                Log.i(TAG, "change: no depth for ${entry.id}, its maps are not made yet")
                return null
            }
            // Made at the canvas of the picture's orientation; a surface of another shape would misplace the line.
            val aspect = maps.field.width.toFloat() / maps.field.height
            if (abs(aspect - width.toFloat() / height) > ASPECT_TOLERANCE) {
                Log.i(TAG, "change: no depth for ${entry.id}, maps ${maps.field.width}x${maps.field.height} do not fit ${width}x$height")
                maps.recycle()
                return null
            }
            return maps
        }

        /** Cheap checks only; prepareChange asks again right before it reads the maps. */
        private fun mayAnimate(canvas: WallpaperGl, entry: WallpaperEntry, outgoing: Shown?, size: SurfaceSize, userPicked: Boolean): Boolean {
            val facts = ChangeFacts(
                canAnimate = canvas.canAnimate,
                userPicked = userPicked,
                visible = isVisible,
                outgoingId = outgoing?.entry?.id,
                outgoingIsVideo = outgoing?.entry?.isVideo == true,
                outgoingVideoHasFrame = video?.hasFrame == true,
                incomingId = entry.id,
                sameShape = outgoing != null && outgoing.size.width == size.width && outgoing.size.height == size.height,
            )
            val blocker = changeBlocker(facts) ?: return true
            Log.i(TAG, "change: plain cut to ${entry.id}, $blocker")
            return false
        }

        /** Linear progress per frame (each change eases its own); stops early when hidden or replaced. */
        private suspend fun playChange(canvas: WallpaperGl, durationMs: Float, width: Int, height: Int, draw: (Float) -> Unit) {
            var progress = 0f
            changePlaying = true
            val timing = FrameTiming()
            try {
                val start = awaitFrame()
                var last = start
                while (progress < 1f && isVisible && canvas === gl) {
                    val drawStart = System.nanoTime()
                    draw(progress)
                    val drawn = System.nanoTime() - drawStart
                    val frame = awaitFrame()
                    timing.add(frame - last, drawn)
                    last = frame
                    progress = ((frame - start) / NANOS_PER_MILLI / durationMs).toFloat().coerceAtMost(1f)
                }
            } finally {
                changePlaying = false
                Log.i(TAG, "change: ${timing.summary()}")
                if (progress < 1f) Log.i(TAG, "change: cut short at ${(progress * PERCENT).toInt()}%, visible=$isVisible")
                // Also on cancellation: a newer change starts from the new picture, not from a half-drawn one.
                if (canvas === gl) canvas.endChange(width, height)
            }
        }

        /** The next vsync, in nanoseconds; on this engine's looper thread. */
        private suspend fun awaitFrame(): Long = suspendCancellableCoroutine { continuation ->
            val choreographer = Choreographer.getInstance()
            val callback = Choreographer.FrameCallback { continuation.resume(it) }
            choreographer.postFrameCallback(callback)
            continuation.invokeOnCancellation { choreographer.removeFrameCallback(callback) }
        }

        /** The same video at another size or fitting only gets a new crop; anything else starts over. */
        private suspend fun playVideo(canvas: WallpaperGl, entry: WallpaperEntry, width: Int, height: Int): Boolean {
            val running = video
            if (running != null && running.entryId == entry.id) {
                val frame = videoFrameFor(entry, width, height)
                if (frame == null) {
                    // Held through a turn, it would otherwise stay paused until the next change.
                    running.abandonTurnHold()
                    return false
                }
                if (canvas !== gl) return false
                running.frame = frame
                running.resumeAfterTurn(width, height)
                return true
            }
            val file = library.videoFileFor(entry.id) ?: return false
            val fitted = loadFitted(entry, width, height) ?: return false
            try {
                val frame = fitted.videoFrame ?: return false
                if (canvas !== gl) return false
                stopVideo()
                // The player draws only while visible, and after a restart Android can call a shown wallpaper hidden.
                canvas.drawStill(fitted.picture, width, height)
                startVideo(canvas, entry, frame, file.path, held = false)
            } finally {
                fitted.picture.recycle()
            }
            return true
        }

        /** The first frame is turned the way the video plays, unlike the decoder's own size. */
        private suspend fun videoFrameFor(entry: WallpaperEntry, width: Int, height: Int): VideoFrame? {
            val still = library.load(entry.id, STILL_EDGE) ?: return null
            try {
                val crop = cropWindow(still.width, still.height, width, height, entry)
                return VideoFrame(crop, still.width, still.height, width, height, averageColourOf(still))
            } finally {
                still.recycle()
            }
        }

        /** [held]: prepared but not started or drawn until [VideoPlayback.releaseHold]. */
        private fun startVideo(canvas: WallpaperGl, entry: WallpaperEntry, frame: VideoFrame, path: String, held: Boolean): VideoPlayback =
            VideoPlayback(entry.id, canvas, frame, held).also {
                video = it
                it.start(path)
            }

        private fun stopVideo() {
            video?.release()
            video = null
        }

        private suspend fun updateColours(entry: WallpaperEntry) {
            if (colouredId == entry.id) return
            val measured = colourCache.measure(entry.id) ?: return
            applyColours(entry.id, measured)
        }

        private fun applyColours(entryId: String, measured: WallpaperColourCache.Measured) {
            if (colouredId == entryId) return
            colours = measured.colours
            MeasuredWallpaper.swatches = measured.swatches
            MeasuredWallpaper.main = measured.main
            colouredId = entryId
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) notifyColorsChanged()
        }

        /** One looping, muted video drawn through [canvas]. Lives and dies on the engine's thread. */
        private inner class VideoPlayback(val entryId: String, private val canvas: WallpaperGl, var frame: VideoFrame, private var held: Boolean) {
            private val texture = canvas.videoTexture()
            private val surface = Surface(texture)
            private val player = MediaPlayer()
            /** Ready to start or pause; false again once the player has failed, where both would throw. */
            private var playable = false

            /** Set first on release: a frame callback already queued must find nothing to draw on. */
            private var released = false

            /** Paused on the frame a turn started from; nothing is drawn over the turn. */
            private var turnHeld = false

            /** A frame reached the surface, so there is one to freeze for a change. */
            var hasFrame = false
                private set

            fun start(path: String) {
                texture.setOnFrameAvailableListener({ redraw() }, handler)
                try {
                    player.setSurface(surface)
                    player.setDataSource(path)
                    player.isLooping = true
                    player.setVolume(0f, 0f)
                    player.setOnPreparedListener {
                        playable = true
                        // Visibility now, not when it was asked for: it may have come back meanwhile.
                        if (isVisible && !held && !turnHeld) it.start()
                    }
                    player.setOnErrorListener { _, what, extra ->
                        Log.w(TAG, "the video $entryId stopped playing: $what/$extra")
                        playable = false
                        true
                    }
                    player.prepareAsync()
                } catch (e: java.io.IOException) {
                    Log.w(TAG, "cannot play the video $entryId", e)
                } catch (e: RuntimeException) {
                    // A file the player rejects, or a state it refuses: the wallpaper keeps its last frame.
                    Log.w(TAG, "the player refused the video $entryId", e)
                }
            }

            fun redraw() {
                // Held under a change or a turn: a frame drawn now would cover it.
                if (released || held || turnHeld) return
                try {
                    canvas.drawVideo(texture, frame)
                    hasFrame = true
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "the video $entryId lost its texture", e)
                }
            }

            fun play() {
                if (playable && !held && !turnHeld && !player.isPlaying) player.start()
            }

            fun abandonTurnHold() {
                turnHeld = false
                if (isVisible) play()
            }

            /** True when the frame on screen went into the turn pictures; without one they keep the stills. */
            fun freezeForTurn(portrait: VideoFrame?, landscape: VideoFrame?): Boolean {
                pause()
                turnHeld = true
                if (!hasFrame || released || (portrait == null && landscape == null)) return false
                return try {
                    canvas.freezeVideoForTurn(texture, portrait, landscape)
                    true
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "could not freeze the video $entryId for the turn; it turns as its still", e)
                    false
                }
            }

            /** Plays on from the frozen frame once its crop fits the surface; before that it would draw stretched. */
            fun resumeAfterTurn(width: Int, height: Int) {
                if (turnOnSurface || frame.width != width || frame.height != height) return
                turnHeld = false
                redraw()
                if (isVisible) play()
            }

            fun releaseHold() {
                if (!held) return
                held = false
                if (isVisible) play()
            }

            /** Pauses and copies the frame on screen into the still a change starts from; false leaves that still unusable. */
            fun freeze(): Boolean {
                pause()
                if (!hasFrame || released) return false
                return try {
                    canvas.freezeVideo(texture, frame)
                    true
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "could not freeze the video $entryId for the change; plain cut instead", e)
                    false
                }
            }

            fun pause() {
                if (playable && player.isPlaying) player.pause()
            }

            fun release() {
                released = true
                playable = false
                texture.setOnFrameAvailableListener(null)
                player.release()
                surface.release()
                texture.release()
            }
        }
    }

    private class Fitted(val picture: Bitmap, val videoFrame: VideoFrame?)

    /** Each orientation's video, by entry id, with its crop for that orientation; null where a still plays. */
    private class TurnVideoFrames(val portrait: Pair<String, VideoFrame>?, val landscape: Pair<String, VideoFrame>?)

    /** What is on the surface, so the same picture at the same size is not drawn twice. */
    private data class Shown(val entry: WallpaperEntry, val size: SurfaceSize)

    /** A change about to play, and how long it takes. */
    private sealed class PreparedChange(val durationMs: Float) {
        class Depth(val outline: Outline, durationMs: Float) : PreparedChange(durationMs)
        class Plain(val effect: TransitionEffect, val speed: TransitionSpeed, durationMs: Float) : PreparedChange(durationMs)

        /** [maps], when the picture has them, put the subject first and centre the ripple on it. */
        class Ascii(val effect: TransitionEffect, val maps: OutlineMapFiles.Stored?, durationMs: Float) : PreparedChange(durationMs) {
            // Kept past the maps, which go as soon as the cells are made.
            val centerX = maps?.centerX ?: CENTRE
            val centerY = maps?.centerY ?: CENTRE
        }
    }

    /** One outline about to play: its maps (until they are on the GPU) and the rolled look. */
    private class Outline(val maps: OutlineMapFiles.Stored, val style: Int, val reveal: Int) {
        // Read before the maps are recycled, which they are as soon as they are on the GPU.
        val mapWidth = maps.field.width
        val mapHeight = maps.field.height
    }

    /** What the surface should show: the collector only restarts when this changes. */
    private data class Target(val entry: WallpaperEntry?, val size: SurfaceSize)

    private data class SurfaceSize(val width: Int, val height: Int, val generation: Int)

    private companion object {
        const val TAG = "PalveraWallpaper"
        const val RELEASE_TIMEOUT_MS = 2_000L

        /** A turn held half way is not waited out for ever: the still goes up after this. */
        const val TURN_WAIT_MS = 1_500L

        /** Bounded: after a process death Android can report the engine hidden while it is on screen. */
        const val VISIBLE_WAIT_MS = 2_500L

        /** How long the home screen stays hidden before the turn pictures leave the GPU; quick app hops keep them. */
        const val TURN_PICTURES_IDLE_MS = 30_000L

        /** Long enough for one turned frame, short enough that a stuck engine thread does not stall the system. */
        const val TURN_REDRAW_TIMEOUT_MS = 100L

        const val STILL_EDGE = 512
        const val NANOS_PER_MILLI = 1_000_000.0
        const val PERCENT = 100
        const val ASPECT_TOLERANCE = 0.01f
        const val CENTRE = 0.5f

    }
}
