package com.openvuture.palvera.ui

import android.content.Context
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.launcher.WallpaperSetter
import com.openvuture.palvera.launcher.home.LayoutOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Another app can change the wallpaper, so the platform's id is compared on every return home. */
class WallOwner(context: Context, private val store: PalveraStore, private val scope: CoroutineScope) {

    private val setter = WallpaperSetter(context)
    private val foreign = MutableStateFlow(false)

    val owner: StateFlow<LayoutOwner> = combine(
        store.settings.map { it.wallpaper.homeEntryId to it.wallpaper.homeWallpaperId }.distinctUntilChanged(),
        foreign,
    ) { (entryId, _), isForeign ->
        if (entryId == null || isForeign) LayoutOwner.Default else LayoutOwner.Wallpaper(entryId)
    }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, LayoutOwner.Default)

    init {
        // A write of our own changes the recorded id; look again so a stale "foreign" clears.
        scope.launch {
            store.settings.map { it.wallpaper.homeWallpaperId }.distinctUntilChanged().collect { check() }
        }
    }

    fun onHomeVisible() {
        scope.launch { check() }
    }

    private suspend fun check() {
        val recorded = store.settings.first().wallpaper.homeWallpaperId
        // A binder call, so off the main thread. An id the platform will not give is no evidence.
        val onWall = withContext(Dispatchers.IO) { setter.homeWallpaperId() }
        foreign.value = onWall != null && onWall != recorded
    }
}
