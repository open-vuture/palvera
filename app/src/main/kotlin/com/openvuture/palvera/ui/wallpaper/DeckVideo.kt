package com.openvuture.palvera.ui.wallpaper

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import java.io.IOException

/** TextureView so it turns and clips with the card; hidden until the first frame to avoid a black flash. */
@Composable
fun DeckVideo(file: File, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var rendering by remember(file) { mutableStateOf(false) }
    val playback = remember(file) { CardPlayback(file) { rendering = true } }
    // A deck left open behind another app or a dark screen must not keep decoding.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(playback, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> playback.pause()
                Lifecycle.Event.ON_START -> playback.resume()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            playback.release()
        }
    }
    AndroidView(
        factory = { TextureView(context).also { view -> playback.attach(view) } },
        modifier = modifier.alpha(if (rendering) 1f else 0f),
    )
}

/** One MediaPlayer bound to one TextureView's surface, for as long as that surface exists. */
private class CardPlayback(private val file: File, private val onFirstFrame: () -> Unit) : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var view: TextureView? = null
    private var videoWidth = 0
    private var videoHeight = 0
    /** Start and pause throw before preparation and after an error, so both are tracked. */
    private var prepared = false
    private var paused = false

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        val output = Surface(texture)
        surface = output
        val created = MediaPlayer()
        player = created
        try {
            created.setSurface(output)
            created.setDataSource(file.path)
            created.isLooping = true
            created.setVolume(0f, 0f)
            created.setOnVideoSizeChangedListener { _, w, h ->
                videoWidth = w
                videoHeight = h
                cropToFill()
            }
            created.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) onFirstFrame()
                false
            }
            created.setOnPreparedListener {
                prepared = true
                if (!paused) it.start()
            }
            created.setOnErrorListener { _, what, extra ->
                // The still stays on the card; nothing else to do.
                prepared = false
                Log.w(TAG, "the deck's video ${file.name} stopped: $what/$extra")
                true
            }
            created.prepareAsync()
        } catch (e: IOException) {
            Log.w(TAG, "cannot play ${file.name} in the deck", e)
        } catch (e: RuntimeException) {
            Log.w(TAG, "the player refused ${file.name} in the deck", e)
        }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = cropToFill()

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    /** A TextureView stretches the video to its own shape; this scales it back up to cover instead. */
    private fun cropToFill() {
        val target = view ?: return
        val viewWidth = target.width.toFloat()
        val viewHeight = target.height.toFloat()
        if (videoWidth == 0 || videoHeight == 0 || viewWidth == 0f || viewHeight == 0f) return
        val videoAspect = videoWidth.toFloat() / videoHeight
        val viewAspect = viewWidth / viewHeight
        val (scaleX, scaleY) = if (videoAspect > viewAspect) videoAspect / viewAspect to 1f else 1f to viewAspect / videoAspect
        target.setTransform(Matrix().apply { setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f) })
    }

    /** Before the surface exists, so the crop has its view and the surface finds its listener. */
    fun attach(textureView: TextureView) {
        view = textureView
        textureView.surfaceTextureListener = this
    }

    fun pause() {
        paused = true
        if (prepared) player?.takeIf { it.isPlaying }?.pause()
    }

    fun resume() {
        paused = false
        if (prepared) player?.takeIf { !it.isPlaying }?.start()
    }

    fun release() {
        prepared = false
        player?.release()
        player = null
        surface?.release()
        surface = null
    }

    private companion object {
        const val TAG = "PalveraDeckVideo"
    }
}
