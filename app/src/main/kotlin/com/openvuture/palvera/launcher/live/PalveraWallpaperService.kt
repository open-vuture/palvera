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
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.data.cropWindow
import com.openvuture.palvera.launcher.MeasuredWallpaper
import com.openvuture.palvera.launcher.WallpaperLibrary
import com.openvuture.palvera.launcher.WallpaperRotation
import com.openvuture.palvera.launcher.WallpaperSetter
import com.openvuture.palvera.launcher.averageColourOf
import com.openvuture.palvera.launcher.depth.OutlineMapFiles
import com.openvuture.palvera.launcher.depth.SubjectSegmenter
import com.openvuture.palvera.launcher.outline.outlineInk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.random.Random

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
        private val turn = TurnTransition(applicationContext, handler, object : TurnTransition.Host {
            override fun canvas(): WallpaperGl? = gl
            override fun mayTurn(): Boolean = isVisible && !isPreview && !outlinePlaying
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

        /** The outline's fragment shader, read once per engine; null leaves every change a plain cut. */
        private var outlineSource: String? = null

        /** The surface's size, with a count of how often it was changed or asked to be redrawn. */
        private val surfaceSize = MutableStateFlow<SurfaceSize?>(null)
        private var gl: WallpaperGl? = null
        private var video: VideoPlayback? = null
        private var shown: Shown? = null

        /** A turned frame is on the surface: a video drawn now would flicker against it. */
        private var turnOnSurface = false

        /** The video's crop for each turn picture it plays in, so a turn can start on the frame on screen. */
        private var turnVideoFrames: TurnVideoFrames? = null

        /** Pixel sends same-size changes and redraws after a change that would cancel the outline. */
        @Volatile private var outlinePlaying = false
        private var colours: WallpaperColors? = null
        private var colouredId: String? = null
        private val colourCache = WallpaperColourCache(library)

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            outlineSource = readOutlineSource()
            scope.launch {
                combine(
                    store.settings.map { it.wallpaper }.distinctUntilChanged(),
                    surfaceSize.filterNotNull(),
                ) { wallpaper, size -> Target(entryFor(wallpaper, size), size) }
                    // A write that leaves the picture alone must not cut a running outline short.
                    .distinctUntilChanged()
                    .collectLatest(::show)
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

        private fun readOutlineSource(): String? = try {
            applicationContext.assets.open(OutlineProgram.FRAGMENT_ASSET).bufferedReader().use { it.readText() }
        } catch (e: java.io.IOException) {
            Log.w(TAG, "the outline shader is missing from the APK", e)
            null
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            handler.post {
                gl = try {
                    WallpaperGl(holder.surface, outlineSource)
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
            val unchanged = outlinePlaying && current != null && current.width == width && current.height == height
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
            if (outlinePlaying) return
            surfaceSize.value?.let { surfaceSize.value = it.copy(generation = it.generation + 1) }
        }

        /** Blocks until the context is gone: the surface it draws on is gone once this returns. */
        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceSize.value = null
            val released = CountDownLatch(1)
            handler.post {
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
            handler.post {
                video?.let { if (visible) it.play() else it.pause() }
                // A turn is armed only while the home screen shows a turnable picture.
                turn.setState(turnReady, visible)
            }
        }

        override fun onComputeColors(): WallpaperColors? = colours

        override fun onDestroy() {
            scope.cancel()
            handler.post {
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

        /** Both orientations' pictures go on the GPU ahead of a turn, so the turn never waits for a load. */
        private suspend fun prepareTurn(size: SurfaceSize) {
            val canvas = gl ?: return
            val wallpaper = store.settings.first().wallpaper
            turnReady = turnPictures.prepare(canvas, wallpaper, size.width, size.height) { canvas === gl }
            turnVideoFrames = if (turnReady) turnVideoFramesFor(wallpaper, size) else null
            turn.setState(turnReady, isVisible)
            val cache = colourCache
            val stills = WallpaperOrientation.entries.mapNotNull(wallpaper::currentFor).filter { !it.isVideo }.map { it.id }.toSet()
            cache.retain(stills)
            for (id in stills) cache.measure(id)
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
            // The line takes the outgoing picture's colour, read before the new one's replaces it.
            val ink = outlineInk(primaryArgb())
            val mayOutline = mayOutline(canvas, entry, outgoing, target.size, store.settings.first().wallpaper)
            val drawn = if (entry.isVideo && !mayOutline) {
                playVideo(canvas, entry, target.size.width, target.size.height)
            } else {
                drawChange(canvas, entry, wanted, outgoing, ink, mayOutline)
            }
            // Only after the change: new colours relaunch the home activity and stall the outline.
            updateColours(entry)
            // Only counts what reached this surface; a replaced surface must be drawn again.
            if (drawn && canvas === gl) shown = wanted
        }

        private fun primaryArgb(): Int? =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) colours?.primaryColor?.toArgb() else null

        /** Transition clock goes up before loading, or the new cutout is drawn over the old picture. */
        @Suppress("LongParameterList")
        private suspend fun drawChange(canvas: WallpaperGl, entry: WallpaperEntry, wanted: Shown, outgoing: Shown?, ink: FloatArray, mayOutline: Boolean): Boolean {
            if (mayOutline) WallpaperTransitionClock.begin()
            try {
                return loadAndDrawChange(canvas, entry, wanted, outgoing, ink)
            } finally {
                if (mayOutline) WallpaperTransitionClock.end()
            }
        }

        /** A video comes in as its first frame under the outline and starts playing once the outline ends. */
        private suspend fun loadAndDrawChange(canvas: WallpaperGl, entry: WallpaperEntry, wanted: Shown, outgoing: Shown?, ink: FloatArray): Boolean {
            val (width, height) = wanted.size
            val outline = prepareOutline(canvas, entry, outgoing, width, height)
            if (outline == null && entry.isVideo) return playVideo(canvas, entry, width, height)
            try {
                val fitted = loadFitted(entry, width, height) ?: return false
                try {
                    // The surface can go while the picture is fitted; its context is released then.
                    if (canvas !== gl) return false
                    // Before the outgoing video goes: a missing file must not leave a still counted as shown.
                    val videoFile = if (entry.isVideo) library.videoFileFor(entry.id) ?: return false else null
                    val incomingFrame = fitted.videoFrame
                    if (outline == null || !freezeOutgoingVideo()) {
                        stopVideo()
                        canvas.drawStill(fitted.picture, width, height)
                        if (videoFile != null && incomingFrame != null) startVideo(canvas, entry, incomingFrame, videoFile.path, held = false)
                        return true
                    }
                    stopVideo()
                    canvas.beginOutline(fitted.picture, outline.maps.field, outline.maps.order)
                    outline.maps.recycle()
                    val incoming = if (videoFile != null && incomingFrame != null) startVideo(canvas, entry, incomingFrame, videoFile.path, held = true) else null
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
                    // Shown from here: the surface ends on the new picture even when the outline is cut short.
                    shown = wanted
                    try {
                        playOutline(canvas, plan)
                    } finally {
                        // The outline ended on the first frame: the video's own first frame replaces it unseen.
                        incoming?.releaseHold()
                    }
                } finally {
                    fitted.picture.recycle()
                }
            } finally {
                outline?.maps?.recycle()
            }
            return true
        }

        /** The picture fitted to the surface; for a video its first frame, and the player's crop from the same decode. */
        private suspend fun loadFitted(entry: WallpaperEntry, width: Int, height: Int): Fitted? {
            val source = library.load(entry.id, maxOf(width, height) * WallpaperRotation.SOURCE_HEADROOM) ?: return null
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

        /** True when there is no video going out, or its frame now stands in the still an outline starts from. */
        private fun freezeOutgoingVideo(): Boolean = video?.freeze() ?: true

        /** Null for a plain cut: whatever [outlineBlocker] refuses, or no maps of the surface's shape. */
        private suspend fun prepareOutline(canvas: WallpaperGl, entry: WallpaperEntry, outgoing: Shown?, width: Int, height: Int): Outline? {
            val settings = store.settings.first().wallpaper
            if (!mayOutline(canvas, entry, outgoing, SurfaceSize(width, height, 0), settings)) return null
            val maps = segmenter.mapsFor(entry) ?: run {
                Log.i(TAG, "outline: plain cut to ${entry.id}, its maps are not made yet")
                return null
            }
            // Made at the canvas of the picture's orientation; a surface of another shape would misplace the line.
            val aspect = maps.field.width.toFloat() / maps.field.height
            if (abs(aspect - width.toFloat() / height) > ASPECT_TOLERANCE) {
                Log.i(TAG, "outline: plain cut to ${entry.id}, maps ${maps.field.width}x${maps.field.height} do not fit ${width}x$height")
                maps.recycle()
                return null
            }
            return Outline(maps, settings.outlineStyle.roll(Random.Default), settings.outlineReveal.roll(Random.Default))
        }

        /** Cheap checks only; prepareOutline asks again right before it reads the maps. */
        private fun mayOutline(canvas: WallpaperGl, entry: WallpaperEntry, outgoing: Shown?, size: SurfaceSize, settings: WallpaperSettings): Boolean {
            val facts = ChangeFacts(
                outlineOn = settings.outline,
                canOutline = canvas.canOutline,
                visible = isVisible,
                outgoingId = outgoing?.entry?.id,
                outgoingIsVideo = outgoing?.entry?.isVideo == true,
                outgoingVideoHasFrame = video?.hasFrame == true,
                incomingId = entry.id,
                sameShape = outgoing != null && outgoing.size.width == size.width && outgoing.size.height == size.height,
            )
            val blocker = outlineBlocker(facts) ?: return true
            Log.i(TAG, "outline: plain cut to ${entry.id}, $blocker")
            return false
        }

        /** Linear frames (the shader eases); stops early when hidden or replaced. */
        private suspend fun playOutline(canvas: WallpaperGl, plan: OutlinePlan) {
            Log.i(TAG, "outline: playing style ${plan.style}, reveal ${plan.reveal}")
            var progress = 0f
            outlinePlaying = true
            val timing = FrameTiming()
            try {
                val start = awaitFrame()
                var last = start
                while (progress < 1f && isVisible && canvas === gl) {
                    val drawStart = System.nanoTime()
                    canvas.drawOutline(plan, progress)
                    val drawn = System.nanoTime() - drawStart
                    val frame = awaitFrame()
                    timing.add(frame - last, drawn)
                    last = frame
                    progress = ((frame - start) / NANOS_PER_MILLI / OUTLINE_MS).toFloat().coerceAtMost(1f)
                }
            } finally {
                outlinePlaying = false
                Log.i(TAG, "outline: ${timing.summary()}")
                if (progress < 1f) Log.i(TAG, "outline: cut short at ${(progress * PERCENT).toInt()}%, visible=$isVisible")
                // Also on cancellation: a newer change starts from the new picture, not from a half-drawn one.
                if (canvas === gl) canvas.endOutline(plan.width, plan.height)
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

            /** A frame reached the surface, so there is one to freeze for an outline. */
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
                // Held under an outline or a turn: a frame drawn now would cover it.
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

            /** Pauses and copies the frame on screen into the still an outline starts from; false leaves that still unusable. */
            fun freeze(): Boolean {
                pause()
                if (!hasFrame || released) return false
                return try {
                    canvas.freezeVideo(texture, frame)
                    true
                } catch (e: IllegalStateException) {
                    Log.w(TAG, "could not freeze the video $entryId for the outline; plain cut instead", e)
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

        /** Long enough for one turned frame, short enough that a stuck engine thread does not stall the system. */
        const val TURN_REDRAW_TIMEOUT_MS = 100L

        const val STILL_EDGE = 512
        const val OUTLINE_MS = 3_000.0
        const val NANOS_PER_MILLI = 1_000_000.0
        const val LINE_WIDTH_DP = 1.25f
        const val PERCENT = 100
        const val ASPECT_TOLERANCE = 0.01f
    }
}
