package com.openvuture.palvera.ui.settings

import android.graphics.SurfaceTexture
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.openvuture.palvera.data.TransitionEffect
import com.openvuture.palvera.launcher.live.TransitionPlayer
import com.openvuture.palvera.ui.theme.Palvera

/** The screen's shape, so an outline's maps (made at the screen's shape) fit the preview. */
@Composable
fun TransitionPreview(effect: TransitionEffect, player: TransitionPlayer, screenAspect: Float, modifier: Modifier = Modifier) {
    val holder = remember(effect) { PreviewSurface(effect, player) }
    Box(
        modifier = modifier
            .height(PREVIEW_HEIGHT)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .padding(Palvera.space.md),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { viewContext -> TextureView(viewContext).apply { surfaceTextureListener = holder } },
            modifier = Modifier.fillMaxHeight().aspectRatio(screenAspect).clip(MaterialTheme.shapes.small),
        )
    }
}

/** The surface (and, once destroyed, its texture) is freed by the player after GL has let go of it, never before. */
private class PreviewSurface(private val effect: TransitionEffect, private val player: TransitionPlayer) : TextureView.SurfaceTextureListener {
    private class Playing(val surface: Surface) {
        lateinit var player: AutoCloseable
        @Volatile var texture: SurfaceTexture? = null

        fun released() {
            surface.release()
            texture?.release()
        }
    }

    private var playing: Playing? = null

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        Log.i(TAG, "surface for $effect is ${width}x$height")
        start(texture, width, height)
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
        stop()
        start(texture, width, height)
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        val current = playing ?: return true
        current.texture = texture
        stop()
        return false
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    private fun start(texture: SurfaceTexture, width: Int, height: Int) {
        val started = Playing(Surface(texture))
        started.player = player.play(effect, started.surface, width, height, started::released)
        playing = started
    }

    fun stop() {
        playing?.player?.close()
        playing = null
    }
}

private val PREVIEW_HEIGHT = 360.dp

private const val TAG = "TransitionPreview"
