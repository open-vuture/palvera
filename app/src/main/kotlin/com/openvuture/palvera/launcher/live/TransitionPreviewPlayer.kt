package com.openvuture.palvera.launcher.live

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import com.openvuture.palvera.R
import com.openvuture.palvera.data.TransitionEffect
import com.openvuture.palvera.data.TransitionGroup
import com.openvuture.palvera.data.TransitionKind
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.launcher.WallpaperLibrary
import com.openvuture.palvera.launcher.WallpaperSetter
import com.openvuture.palvera.launcher.depth.OutlineMapFiles
import com.openvuture.palvera.launcher.depth.SubjectSegmenter
import com.openvuture.palvera.launcher.outline.outlineInk
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Plays one change over and over on a surface; [onReleased] runs once GL has let go of it. */
fun interface TransitionPlayer {
    fun play(effect: TransitionEffect, surface: Surface, width: Int, height: Int, onReleased: () -> Unit): AutoCloseable
}

/** The live wallpaper's own shaders on a small surface, between two of the user's pictures. */
class TransitionPreviewPlayer(
    private val context: Context,
    private val wallpaper: () -> WallpaperSettings,
) : TransitionPlayer {

    private val library = WallpaperLibrary(context)
    private val setter = WallpaperSetter(context)
    private val segmenter by lazy { SubjectSegmenter(context) }
    private val glyphFace by lazy { checkNotNull(context.resources.getFont(R.font.space_mono)) }
    private val outlineSource by lazy { readShader(OutlineProgram.FRAGMENT_ASSET) }
    private val changeSource by lazy { readShader(ChangeProgram.FRAGMENT_ASSET) }
    private val asciiSource by lazy { readShader(AsciiProgram.FRAGMENT_ASSET) }

    /** Only the shader this effect plays: compiling all three made the preview stay blank for seconds on the phone. */
    private fun sourcesFor(effect: TransitionEffect): ChangeShaderSources = when (effect.kind) {
        TransitionKind.Normal -> ChangeShaderSources(outline = null, change = changeSource, ascii = null)
        TransitionKind.Ascii -> ChangeShaderSources(outline = null, change = null, ascii = asciiSource)
        TransitionKind.Depth, TransitionKind.Special -> ChangeShaderSources(outline = outlineSource, change = null, ascii = null)
    }

    override fun play(effect: TransitionEffect, surface: Surface, width: Int, height: Int, onReleased: () -> Unit): AutoCloseable {
        val thread = HandlerThread("transition-preview").apply { start() }
        val handler = Handler(thread.looper)
        val scope = CoroutineScope(SupervisorJob() + handler.asCoroutineDispatcher())
        var gl: WallpaperGl? = null
        scope.launch {
            try {
                Log.i(TAG, "preview of $effect starts at ${width}x$height")
                loop(effect, width, height) {
                    WallpaperGl(surface, sourcesFor(effect)).also { gl = it }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                // A preview must never take the home screen down with it.
                Log.w(TAG, "the preview of $effect at ${width}x$height stopped", e)
            } catch (e: OutOfMemoryError) {
                Log.w(TAG, "no memory for the preview of $effect at ${width}x$height", e)
            }
        }
        return AutoCloseable {
            scope.cancel()
            // Released on the GL thread, after the loop: the surface goes only once EGL has let go of it.
            handler.post {
                gl?.release()
                onReleased()
                thread.quitSafely()
            }
        }
    }

    /** GL comes up on this thread while the first picture decodes beside it, so the still shows as early as it can. */
    private suspend fun loop(effect: TransitionEffect, width: Int, height: Int, createGl: () -> WallpaperGl) {
        val made = mutableListOf<() -> Unit>()
        try {
            val began = SystemClock.elapsedRealtime()
            val (firstEntry, secondEntry) = pictureEntries(width, height)
            var glMs = 0L
            // Undispatched: the decode reaches its pool before GL blocks this thread (notes: Start).
            val (canvas, first) = coroutineScope {
                val firstLoad = async(start = CoroutineStart.UNDISPATCHED) { pictureOf(firstEntry, width, height, made) }
                val glStart = SystemClock.elapsedRealtime()
                val canvas = createGl()
                glMs = SystemClock.elapsedRealtime() - glStart
                canvas to firstLoad.await()
            }
            canvas.drawStill(first.bitmap, width, height)
            val shown = SystemClock.elapsedRealtime()
            Log.i(TAG, "preview of $effect drew its first still after ${shown - began} ms, GL took $glMs ms")
            val pictures = listOf(first, pictureOf(secondEntry, width, height, made))
            val ink = outlineInk(primaryArgb())
            var index = 0
            var wait = (HOLD_MS - (SystemClock.elapsedRealtime() - shown)).coerceAtLeast(0)
            while (true) {
                delay(wait)
                wait = HOLD_MS
                val next = pictures[(index + 1) % pictures.size]
                val frame = begin(canvas, effect, next, ink, width, height, made)
                if (frame == null) canvas.drawStill(next.bitmap, width, height) else playFrames(canvas, frame, width, height)
                index++
            }
        } finally {
            synchronized(made) { made.toList().also { made.clear() } }.forEach { it() }
        }
    }

    /** A picture at the preview's size, and what its change needs, made the first time it comes in. */
    private class Picture(val entry: WallpaperEntry?, val bitmap: Bitmap) {
        var maps: OutlineMapFiles.Stored? = null
        var mapsRead = false
        var art: AsciiArt? = null
        var artBuilt = false
    }

    private class Frame(val durationMs: Float, val draw: (Float) -> Unit)

    /** Registered in [made] inside the uncancellable build: a cancelled caller never gets the result back. */
    private suspend fun <T : Any> keep(made: MutableList<() -> Unit>, recycle: (T) -> Unit, build: suspend () -> T?): T? {
        val built = withContext(NonCancellable + Dispatchers.Default) {
            build()?.also { result -> synchronized(made) { made += { recycle(result) } } }
        } ?: return null
        coroutineContext.ensureActive()
        return built
    }

    /** The picture up now and another of the same orientation. */
    private fun pictureEntries(width: Int, height: Int): Pair<WallpaperEntry?, WallpaperEntry?> {
        val settings = wallpaper()
        val orientation = WallpaperOrientation.of(width, height)
        val stills = settings.entriesFor(orientation).filter { !it.isVideo }
        val first = settings.currentFor(orientation)?.takeIf { !it.isVideo } ?: stills.firstOrNull()
        return first to stills.firstOrNull { it.id != first?.id }
    }

    /** A plain ground stands in for a missing or unreadable picture. */
    private suspend fun pictureOf(entry: WallpaperEntry?, width: Int, height: Int, made: MutableList<() -> Unit>): Picture {
        val bitmap = entry?.let { keep(made, Bitmap::recycle) { fitted(it, width, height) } }
        return if (bitmap != null) {
            Picture(entry, bitmap)
        } else {
            Picture(null, checkNotNull(keep(made, Bitmap::recycle) { plainGround(width, height) }))
        }
    }

    private suspend fun fitted(entry: WallpaperEntry, width: Int, height: Int): Bitmap? {
        val source = library.loadFor(entry, width, height) ?: return null
        return try {
            setter.render(source, entry, width, height)
        } finally {
            source.recycle()
        }
    }

    private fun plainGround(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(PLAIN_GROUND) }

    private suspend fun mapsOf(picture: Picture, made: MutableList<() -> Unit>): OutlineMapFiles.Stored? {
        if (!picture.mapsRead) {
            picture.mapsRead = true
            picture.maps = picture.entry?.let { entry -> keep(made, OutlineMapFiles.Stored::recycle) { segmenter.mapsFor(entry) } }
        }
        return picture.maps
    }

    /** Null where this device or this picture cannot play the change: the preview cuts instead. */
    @Suppress("LongParameterList")
    private suspend fun begin(
        canvas: WallpaperGl,
        effect: TransitionEffect,
        next: Picture,
        ink: FloatArray,
        width: Int,
        height: Int,
        made: MutableList<() -> Unit>,
    ): Frame? {
        val speed = wallpaper().transitions.speed
        return when (effect.kind) {
            TransitionKind.Normal -> {
                if (!canvas.canAnimatePlain || effect == TransitionEffect.Cut) return null
                canvas.beginChange(next.bitmap)
                val plan = plainChangePlan(effect, speed, width, height, ink)
                Frame(ChangeTiming.plainMs(effect, speed)) { progress -> canvas.drawPlainChange(plan, plan.easing.apply(progress)) }
            }
            TransitionKind.Ascii -> {
                if (!canvas.canAscii) return null
                val maps = mapsOf(next, made)
                if (!next.artBuilt) {
                    next.artBuilt = true
                    next.art = keep(made, AsciiArt::recycle) {
                        buildAsciiArt(maps?.field, next.bitmap, width, height, canvas.maxTextureSize, context.resources.displayMetrics.density, glyphFace)
                    }
                }
                val art = next.art ?: return null
                canvas.beginAscii(next.bitmap, art.cells, art.atlas)
                val plan = AsciiPlan(effect.shaderIndex, width, height, art.levels, maps?.centerX ?: CENTRE, maps?.centerY ?: CENTRE)
                Frame(ChangeTiming.asciiMs(effect, speed)) { progress -> canvas.drawAscii(plan, progress) }
            }
            TransitionKind.Depth, TransitionKind.Special -> {
                if (!canvas.canOutline) return null
                val maps = mapsOf(next, made) ?: return null
                canvas.beginOutline(next.bitmap, maps.field, maps.order)
                val plan = outlinePlan(effect, maps, ink, width, height)
                Frame(ChangeTiming.depthMs(speed)) { progress -> canvas.drawOutline(plan, progress) }
            }
        }
    }

    /** A subject style plays with the first background, a background with the first style. */
    private fun outlinePlan(effect: TransitionEffect, maps: OutlineMapFiles.Stored, ink: FloatArray, width: Int, height: Int): OutlinePlan {
        val firstStyle = TransitionEffect.of(TransitionKind.Depth, TransitionGroup.Subject).first().shaderIndex
        val firstReveal = TransitionEffect.of(TransitionKind.Depth, TransitionGroup.Background).first().shaderIndex
        return OutlinePlan(
            mapWidth = maps.field.width,
            mapHeight = maps.field.height,
            lineWidth = LINE_WIDTH_DP * context.resources.displayMetrics.density,
            ink = ink,
            subjectX = maps.centerX,
            subjectY = maps.centerY,
            style = if (effect.group == TransitionGroup.Background) firstStyle else effect.shaderIndex,
            reveal = when (effect.group) {
                TransitionGroup.Background -> effect.shaderIndex
                TransitionGroup.Subject -> firstReveal
                null -> 0
            },
            width = width,
            height = height,
        )
    }

    private suspend fun playFrames(canvas: WallpaperGl, frame: Frame, width: Int, height: Int) {
        var progress = 0f
        try {
            val start = awaitFrame()
            while (progress < 1f) {
                frame.draw(progress)
                val now = awaitFrame()
                progress = ((now - start) / NANOS_PER_MILLI / frame.durationMs).toFloat().coerceAtMost(1f)
            }
        } finally {
            canvas.endChange(width, height)
        }
    }

    private suspend fun awaitFrame(): Long = suspendCancellableCoroutine { continuation ->
        val choreographer = Choreographer.getInstance()
        val callback = Choreographer.FrameCallback { continuation.resume(it) }
        choreographer.postFrameCallback(callback)
        continuation.invokeOnCancellation { choreographer.removeFrameCallback(callback) }
    }

    /** The outline takes the outgoing picture's colour, as on the wall. */
    private fun primaryArgb(): Int? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
        } else {
            null
        }

    private fun readShader(asset: String): String? = try {
        context.assets.open(asset).bufferedReader().use { it.readText() }
    } catch (e: java.io.IOException) {
        Log.w(TAG, "the shader $asset is missing from the APK", e)
        null
    }

    private companion object {
        const val TAG = "TransitionPreview"
        const val HOLD_MS = 900L
        const val NANOS_PER_MILLI = 1_000_000.0
        const val CENTRE = 0.5f
        val PLAIN_GROUND = Color.rgb(0x1D, 0x1E, 0x20)
    }
}
