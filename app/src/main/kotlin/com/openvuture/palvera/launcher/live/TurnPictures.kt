package com.openvuture.palvera.launcher.live

import android.graphics.Bitmap
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.launcher.WallpaperLibrary
import com.openvuture.palvera.launcher.WallpaperSetter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Fitted exactly as the engine fits each orientation, so a turn ends on the plain still. */
internal class TurnPictures(private val library: WallpaperLibrary, private val setter: WallpaperSetter) {

    /** Which pictures at which screen size; the same key needs no second load. */
    data class Key(val portrait: WallpaperEntry, val landscape: WallpaperEntry, val shortSide: Int, val longSide: Int)

    private class Fitted(val portrait: Bitmap, val landscape: Bitmap) {
        fun recycle() {
            portrait.recycle()
            landscape.recycle()
        }
    }

    private fun keyFor(wallpaper: WallpaperSettings, width: Int, height: Int): Key? {
        val (upright, side) = turnStills(wallpaper) ?: return null
        return Key(upright, side, minOf(width, height), maxOf(width, height))
    }

    /** Which canvas holds which pair; a null key is a canvas holding something else, still to unload. */
    private var loaded: Pair<WallpaperGl, Key?>? = null

    /** Bumped when the canvas's pictures change under a load, which then must not put stills back. */
    private var generation = 0

    /** Preloads both pictures so a turn never waits; isCurrent covers the second-long fitting. */
    suspend fun prepare(canvas: WallpaperGl, wallpaper: WallpaperSettings, width: Int, height: Int, isCurrent: () -> Boolean): Boolean {
        val key = keyFor(wallpaper, width, height)
        if (key == null) {
            if (loaded?.first === canvas) canvas.tilt.unload()
            loaded = null
            return false
        }
        if (loaded == canvas to key) return true
        val startedAt = generation
        val fitted = load(key) ?: return false
        try {
            if (!isCurrent() || generation != startedAt) return false
            canvas.tilt.load(fitted.portrait, fitted.landscape)
            loaded = canvas to key
        } finally {
            fitted.recycle()
        }
        return true
    }

    /** The surface went, and its textures with it. */
    fun forget() {
        loaded = null
        generation++
    }

    /** Hidden for a while: both pictures leave the GPU and come back with the next prepare. */
    fun release(canvas: WallpaperGl) {
        if (loaded?.first === canvas) canvas.tilt.unload()
        loaded = null
        generation++
    }

    /** A turn put a video frame over the stills: they are loaded again for the next one. */
    fun overwritten() {
        loaded = loaded?.let { it.first to null }
        generation++
    }

    /** Both pictures fitted, or null when one cannot be read. Off the engine thread for the fitting. */
    private suspend fun load(key: Key): Fitted? {
        val portrait = fitted(key.portrait, key.shortSide, key.longSide) ?: return null
        // Also on cancellation: a turn's surface changes restart the load mid-way.
        var landscape: Bitmap? = null
        try {
            landscape = fitted(key.landscape, key.longSide, key.shortSide)
        } finally {
            if (landscape == null) portrait.recycle()
        }
        return landscape?.let { Fitted(portrait, it) }
    }

    private suspend fun fitted(entry: WallpaperEntry, width: Int, height: Int): Bitmap? = fitStill(library, setter, entry, width, height)
}

/** Shared by the engine's turn and TurnBackdrop so both cross the same two pictures; a video turns as its still. */
internal fun turnStills(wallpaper: WallpaperSettings): Pair<WallpaperEntry, WallpaperEntry>? {
    val portrait = wallpaper.currentFor(WallpaperOrientation.Portrait)
    val landscape = wallpaper.currentFor(WallpaperOrientation.Landscape)
    val upright = portrait ?: landscape ?: return null
    val side = landscape ?: upright
    return upright to side
}

/** [entry] fitted to [width] x [height] exactly as the engine fits it. Off the calling thread for the fitting. */
internal suspend fun fitStill(library: WallpaperLibrary, setter: WallpaperSetter, entry: WallpaperEntry, width: Int, height: Int): Bitmap? {
    val source = library.loadFor(entry, width, height) ?: return null
    return withContext(Dispatchers.Default) {
        try {
            setter.render(source, entry, width, height)
        } finally {
            source.recycle()
        }
    }
}
