package com.openvuture.palvera

import android.content.Context
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.launcher.NowPlaying
import com.openvuture.palvera.launcher.NowPlayingSource
import com.openvuture.palvera.launcher.phone.PhoneControls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Process-lived state the island needs when the activity is gone; keep it deliberately small. */
@OptIn(ExperimentalCoroutinesApi::class)
class PalveraContainer(context: Context) {

    private val appContext = context.applicationContext

    /** Never cancelled: a service-bound scope would kill the media subscription the home screen shares. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val store = PalveraStore(appContext)

    private val media = NowPlayingSource(appContext)

    private val _mediaAccess = MutableStateFlow(media.hasAccess())

    val mediaAccess: StateFlow<Boolean> = _mediaAccess.asStateFlow()

    /** Shared because each collector of observe() registers its own session callbacks. */
    val nowPlaying: StateFlow<NowPlaying?> = _mediaAccess
        .flatMapLatest { granted -> if (granted) media.observe() else flowOf(null) }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun refreshMediaAccess() {
        _mediaAccess.value = media.hasAccess()
    }

    fun playPause() = media.playPause()

    fun next() = media.next()

    fun previous() = media.previous()

    fun seekTo(positionMs: Long) = media.seekTo(positionMs)

    /** Lazy: finding the torch asks the camera service, which a widget-only process never needs. */
    val phone by lazy { PhoneControls(appContext) }

    private companion object {
        /** Matches what the view model used, so closing the launcher does not restart sessions. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** Cached fallback: each new container starts its own media listener thread. */
val Context.palvera: PalveraContainer
    get() = when (val app = applicationContext) {
        is PalveraApplication -> app.container
        else -> synchronized(fallbackLock) {
            fallbackContainer ?: PalveraContainer(app).also { fallbackContainer = it }
        }
    }

private val fallbackLock = Any()

@Volatile
private var fallbackContainer: PalveraContainer? = null
