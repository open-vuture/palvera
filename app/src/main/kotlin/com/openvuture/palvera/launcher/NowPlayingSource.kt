package com.openvuture.palvera.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.HandlerThread
import android.provider.Settings
import android.util.Log
import com.openvuture.palvera.R
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class NowPlaying(
    val title: String,
    val subtitle: String,
    val artwork: Bitmap?,
    val isPlaying: Boolean,
    val canSkipNext: Boolean,
    val canSkipPrevious: Boolean,
    val packageName: String,
    /** Sessions publish snapshots; see [positionAt] instead of polling the binder every tick. */
    val position: Long,
    val positionUpdatedAt: Long,
    val playbackSpeed: Float,
    /** Length in millis, or null where the session publishes none. Streams often do not. */
    val duration: Long?,
    val canSeek: Boolean,
) {
    /** Projects at the session's own speed; a 1.5x podcast would drift at 1.0x. */
    fun positionAt(elapsedRealtime: Long): Long {
        if (!isPlaying) return position

        val moved = ((elapsedRealtime - positionUpdatedAt) * playbackSpeed).toLong()
        val projected = position + moved.coerceAtLeast(0L)
        return duration?.let { projected.coerceAtMost(it) } ?: projected
    }

    fun progressAt(elapsedRealtime: Long): Float? {
        val total = duration?.takeIf { it > 0 } ?: return null
        return (positionAt(elapsedRealtime).toFloat() / total).coerceIn(0f, 1f)
    }
}

/** Needs notification access; without it reports nothing instead of failing. */
class NowPlayingSource(private val context: Context) {

    private val listener = ComponentName(context, PalveraNotificationListener::class.java)

    // Session callbacks want a looper, and the main one is the frame path.
    private val thread = HandlerThread("palvera-media").apply { start() }
    private val handler = Handler(thread.looper)

    private val manager: MediaSessionManager? =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

    /** The media session manager checks the component, not the package. */
    fun hasAccess(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            ENABLED_LISTENERS,
        ).orEmpty()

        return enabled.split(':')
            .any { ComponentName.unflattenFromString(it) == listener }
    }

    /** Telecom/Bluetooth sessions never play; the list head would show an empty player. */
    private fun activeController(): MediaController? = try {
        manager?.getActiveSessions(listener).orEmpty().bestOfThem()
    } catch (e: SecurityException) {
        // The grant was withdrawn between the check and the call.
        Log.w(TAG, "no notification access, so no media session", e)
        null
    }

    /** The best of a list already in hand, so a re-rank costs no `getActiveSessions` call. */
    private fun List<MediaController>.bestOfThem(): MediaController? = mapNotNull { controller ->
        val playback = controller.playbackState
        val rank = rankOfSession(
            state = playback?.state,
            positionMs = playback?.position ?: 0L,
            isLocal = controller.isLocalPlayback(),
        )
        rank?.let { controller to it }
    }
        // The first of the best rank, so the platform's own order still settles a tie.
        .minByOrNull { (_, rank) -> rank }
        ?.first

    /** Unknown counts as local: missing playback info is likelier a gap than a remote player. */
    private fun MediaController.isLocalPlayback(): Boolean =
        playbackInfo?.playbackType != MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE

    fun current(): NowPlaying? = activeController()?.toNowPlaying()

    fun observe(): Flow<NowPlaying?> = callbackFlow {
        if (manager == null || !hasAccess()) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        // All sessions are followed: an unsubscribed one announces nothing when it starts playing.
        var followed: List<MediaController> = emptyList()

        fun republish() {
            trySend(followed.bestOfThem()?.toNowPlaying())
        }

        val playbackCallback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) = republish()

            override fun onMetadataChanged(metadata: MediaMetadata?) = republish()

            // A session that starts casting must lose its rank without any other event.
            override fun onAudioInfoChanged(info: MediaController.PlaybackInfo) = republish()

            // Not null outright: another session may still be the answer.
            override fun onSessionDestroyed() = republish()
        }

        fun follow(sessions: List<MediaController>) {
            followed.forEach { it.unregisterCallback(playbackCallback) }
            followed = sessions
            sessions.forEach { it.registerCallback(playbackCallback, handler) }
            republish()
        }

        fun activeSessions(): List<MediaController> = try {
            manager.getActiveSessions(listener)
        } catch (e: SecurityException) {
            Log.w(TAG, "no notification access, so no media sessions", e)
            emptyList()
        }

        val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
            // The listener hands the list over, so nothing here asks for it again.
            follow(sessions.orEmpty())
        }

        try {
            manager.addOnActiveSessionsChangedListener(sessionsListener, listener, handler)
        } catch (e: SecurityException) {
            Log.w(TAG, "cannot subscribe to media sessions", e)
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        // Posted so `followed` is only touched on the callback thread.
        handler.post { follow(activeSessions()) }

        awaitClose {
            handler.post {
                followed.forEach { it.unregisterCallback(playbackCallback) }
                followed = emptyList()
            }
            manager.removeOnActiveSessionsChangedListener(sessionsListener)
        }
    }

    /** The source is dead after this. */
    fun release() {
        thread.quitSafely()
    }

    fun playPause() = activeController()?.let { controller ->
        if (controller.playbackState?.isPlaying == true) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun next() = activeController()?.transportControls?.skipToNext()

    fun previous() = activeController()?.transportControls?.skipToPrevious()

    fun seekTo(positionMs: Long) = activeController()?.transportControls?.seekTo(positionMs)

    private fun MediaController.toNowPlaying(): NowPlaying? {
        val state = playbackState ?: return null
        val description = metadata?.description

        if (!isWorthShowing(state.state, state.position)) return null

        // 0 or -1 both mean unknown; a bar out of zero is always full.
        val length = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 }

        return NowPlaying(
            title = description?.title?.toString().orEmpty().ifEmpty { context.getString(R.string.island_playing_fallback) },
            subtitle = description?.subtitle?.toString()
                ?: description?.description?.toString().orEmpty(),
            artwork = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: description?.iconBitmap,
            isPlaying = state.isPlaying,
            canSkipNext = state.actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
            canSkipPrevious = state.actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
            packageName = packageName,
            position = state.position,
            positionUpdatedAt = state.lastPositionUpdateTime,
            // Reported as 0 by a session that never set it, which would freeze the bar.
            playbackSpeed = state.playbackSpeed.takeIf { it > 0f } ?: 1f,
            duration = length,
            canSeek = state.actions and PlaybackState.ACTION_SEEK_TO != 0L,
        )
    }

    private val PlaybackState.isPlaying: Boolean
        get() = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING

    private companion object {
        const val TAG = "NowPlaying"

        /** `Settings.Secure.ENABLED_NOTIFICATION_LISTENERS`, which is not public API. */
        const val ENABLED_LISTENERS = "enabled_notification_listeners"
    }
}

/** Lowest wins: playing here, playing remote, paused here, paused remote. */
internal fun rankOfSession(state: Int?, positionMs: Long, isLocal: Boolean): Int? {
    if (!isWorthShowing(state, positionMs)) return null

    val playing = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
    return when {
        playing && isLocal -> 0
        playing -> 1
        isLocal -> 2
        else -> 3
    }
}

/** Paused counts only once position moved; fresh never-played sessions look paused too. */
internal fun isWorthShowing(state: Int?, positionMs: Long = 0L): Boolean = when (state) {
    PlaybackState.STATE_PLAYING,
    PlaybackState.STATE_BUFFERING,
    -> true

    PlaybackState.STATE_PAUSED -> positionMs > 0L

    else -> false
}
