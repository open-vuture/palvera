package com.openvuture.palvera.launcher.depth

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.annotation.StringRes
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.launcher.WallpaperLibrary
import com.openvuture.palvera.launcher.WallpaperRotation
import com.openvuture.palvera.launcher.WallpaperSetter
import java.io.File
import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface Cutout {
    /** Cutout and wallpaper drawn with one transform line up; the system's drawing does not. */
    data class Ready(val bitmap: Bitmap, val background: Bitmap) : Cutout

    /** The model found nothing to lift out, or found everything. */
    data object NoSubject : Cutout

    /** [reason] is a string resource, shown as the row under Depth effect in settings. */
    data class Failed(@StringRes val reason: Int) : Cutout
}

/** Finds a wallpaper's subject once per picture and fitting and caches it on disk. */
class SubjectSegmenter(private val context: Context) {

    private val library = WallpaperLibrary(context)
    private val setter = WallpaperSetter(context)
    private val model = SubjectModel(context)

    private val directory: File
        get() = File(context.filesDir, DIRECTORY).apply { mkdirs() }

    private val mapFiles get() = OutlineMapFiles(directory)

    /** One run at a time process-wide: overlapping runs doubled memory and deleted results. */
    suspend fun cutoutFor(entry: WallpaperEntry, recompute: Boolean): Cutout = withContext(Dispatchers.Default) {
        RUN.withLock { cutoutLocked(entry, recompute) }
    }

    private suspend fun cutoutLocked(entry: WallpaperEntry, recompute: Boolean): Cutout {
        val (width, height) = setter.canvasFor(entry.orientation)
        val key = depthKey(entry, width, height)
        val files = filesFor(key)

        if (!recompute) {
            if (files.none.exists()) return Cutout.NoSubject
            loadStored(files)?.let { return it }
        } else {
            // Asked to look again: every stored answer for this picture is the one being questioned.
            listOf(files.mask, files.none, files.image, files.background).forEach { it.delete() }
            // The maps were built from that mask; prepare builds them again from the new one.
            mapFiles.delete(key)
        }

        return try {
            compute(entry, width, height, key, files)
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "not enough memory to find the subject of ${entry.id}", e)
            Cutout.Failed(R.string.wallpaper_depth_out_of_memory)
        } catch (e: IOException) {
            Log.w(TAG, "could not read the model or write the cutout for ${entry.id}", e)
            Cutout.Failed(R.string.wallpaper_depth_model_unreadable)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "the model rejected the picture ${entry.id}", e)
            Cutout.Failed(R.string.wallpaper_depth_picture_unreadable)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "the model failed on the picture ${entry.id}", e)
            Cutout.Failed(R.string.wallpaper_depth_picture_unreadable)
        } catch (e: LinkageError) {
            // The native runtime missing for this processor, or failing to start: no crash for it.
            Log.w(TAG, "the depth runtime could not start for ${entry.id}", e)
            Cutout.Failed(R.string.wallpaper_depth_unsupported_device)
        }
    }

    /** Both pictures from disk, or null when either is missing: an older build stored only one. */
    private fun loadStored(files: Files): Cutout.Ready? {
        if (!files.image.exists() || !files.background.exists()) return null
        // Hardware bitmaps live in graphics memory: two screen-sized pictures stay off the heap.
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE }
        val cutout = BitmapFactory.decodeFile(files.image.path, options) ?: return null
        val background = BitmapFactory.decodeFile(files.background.path, options) ?: return null
        return Cutout.Ready(cutout, background)
    }

    private suspend fun compute(entry: WallpaperEntry, width: Int, height: Int, key: String, files: Files): Cutout {
        val source = library.load(entry.id, longestEdge = maxOf(width, height) * WallpaperRotation.SOURCE_HEADROOM)
            ?: return Cutout.Failed(R.string.wallpaper_depth_picture_gone)
        coroutineContext.ensureActive()
        val fitted = try {
            setter.render(source, entry, width, height)
        } finally {
            source.recycle()
        }

        var handedOut = false
        try {
            coroutineContext.ensureActive()
            // A mask found ahead of time skips the model run.
            val mask = readMask(files.mask) ?: model.segment(fitted)?.also { writeMask(it, files.mask, key) }
                ?: return Cutout.Failed(R.string.wallpaper_depth_model_shape)
            coroutineContext.ensureActive()

            if (!mask.hasSubject) {
                clearAllBut(key)
                files.none.createNewFile()
                return Cutout.NoSubject
            }
            val cutout = paintCutout(fitted, mask)
            // Only the current picture's cutout is kept; twenty would be hundreds of MB.
            clearAllBut(key)
            // The background goes first: a cutout without its background is not an answer.
            writeAtomically(fitted, files.background, "$key$PARTIAL_SUFFIX")
            writeAtomically(cutout, files.image, "$key$PARTIAL_SUFFIX")
            handedOut = true
            return Cutout.Ready(cutout, fitted)
        } finally {
            if (!handedOut) fitted.recycle()
        }
    }

    /** Written aside and renamed, so a stopped run never leaves a half PNG. */
    private fun writeAtomically(bitmap: Bitmap, target: File, partialName: String) {
        val partial = File(directory, partialName)
        partial.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        if (!partial.renameTo(target)) throw IOException("could not move ${partial.name} into place")
    }

    private class Files(val image: File, val background: File, val none: File, val mask: File)

    private fun filesFor(key: String) = Files(
        image = File(directory, "$key$IMAGE_SUFFIX"),
        background = File(directory, "$key$BACKGROUND_SUFFIX"),
        none = File(directory, "$key$NONE_SUFFIX"),
        mask = File(directory, "$key$MASK_SUFFIX"),
    )

    /** Full-size cutouts belong to the picture on the wall only; masks and marks stay. */
    private fun clearAllBut(key: String) {
        directory.listFiles()
            ?.filterNot { keyOf(it) == key || ANSWER_SUFFIXES.any(it.name::endsWith) }
            ?.forEach { it.delete() }
    }

    /** The key a stored file belongs to: its name without the suffix it was written with. */
    private fun keyOf(file: File): String =
        SUFFIXES.firstOrNull { file.name.endsWith(it) }?.let { file.name.removeSuffix(it) } ?: file.name

    /** Segments new pictures ahead of time, one lock per picture; prunes removed ones. [onProgress] counts only pictures with work left. */
    suspend fun prepare(
        entries: List<WallpaperEntry>,
        withMaps: Boolean,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.Default) {
        // Pruned by picture, not key: other-orientation answers stay valid; old model versions go.
        val ids = entries.map { it.id }.toSet()
        RUN.withLock {
            directory.listFiles()
                ?.filter { file ->
                    val key = keyOf(file)
                    ANSWER_SUFFIXES.any(file.name::endsWith) && (depthKeyEntryId(key) !in ids || !key.endsWith("_m$MODEL_VERSION"))
                }
                ?.forEach { it.delete() }
        }
        // Under the lock: MAPS_OUT_OF_MEMORY is only touched there.
        val pending = RUN.withLock { entries.filter { entry -> hasWorkLeft(entry, withMaps) } }
        if (pending.isEmpty()) return@withContext
        onProgress(0, pending.size)
        pending.forEachIndexed { index, entry ->
            coroutineContext.ensureActive()
            // Each picture at the canvas of its own orientation, the one it is shown in.
            val (width, height) = setter.canvasFor(entry.orientation)
            RUN.withLock { prepareLocked(entry, width, height, withMaps) }
            onProgress(index + 1, pending.size)
        }
    }

    private fun hasWorkLeft(entry: WallpaperEntry, withMaps: Boolean): Boolean {
        val (width, height) = setter.canvasFor(entry.orientation)
        val key = depthKey(entry, width, height)
        val files = filesFor(key)
        return needsPreparing(
            hasNoSubject = files.none.exists(),
            hasMask = files.mask.exists(),
            hasMaps = mapFiles.exists(key),
            wantMaps = withMaps && key !in MAPS_OUT_OF_MEMORY,
        )
    }

    private suspend fun prepareLocked(entry: WallpaperEntry, width: Int, height: Int, withMaps: Boolean) {
        val key = depthKey(entry, width, height)
        val files = filesFor(key)
        val hasMask = files.mask.exists()
        // A picture whose maps ran out of memory once would run out again on every settings change.
        val wantMaps = withMaps && key !in MAPS_OUT_OF_MEMORY
        if (!needsPreparing(files.none.exists(), hasMask, mapFiles.exists(key), wantMaps)) return
        try {
            val source = library.load(entry.id, longestEdge = maxOf(width, height) * WallpaperRotation.SOURCE_HEADROOM) ?: return
            val fitted = try {
                setter.render(source, entry, width, height)
            } finally {
                source.recycle()
            }
            try {
                coroutineContext.ensureActive()
                val mask = readMask(files.mask) ?: model.segment(fitted) ?: return
                if (!hasMask) {
                    if (!mask.hasSubject) {
                        files.none.createNewFile()
                        return
                    }
                    writeMask(mask, files.mask, key)
                }
                coroutineContext.ensureActive()
                if (wantMaps) buildMapsOnce(fitted, mask, key)
            } finally {
                fitted.recycle()
            }
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "not enough memory to prepare the subject of ${entry.id}", e)
        } catch (e: IOException) {
            Log.w(TAG, "could not prepare the subject of ${entry.id}", e)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "the model rejected the picture ${entry.id}", e)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "the model failed on the picture ${entry.id}", e)
        } catch (e: LinkageError) {
            Log.w(TAG, "the depth runtime could not start for ${entry.id}", e)
        }
    }

    /** The outline maps for [key]; out of memory, the key is remembered and never tried again in this process. */
    private fun buildMapsOnce(fitted: Bitmap, mask: SubjectMask, key: String) {
        val maps = try {
            buildOutlineMaps(fitted, mask, key.hashCode().toLong())
        } catch (e: OutOfMemoryError) {
            MAPS_OUT_OF_MEMORY += key
            Log.w(TAG, "not enough memory for the outline maps of $key; not tried again until the app restarts", e)
            return
        }
        maps?.let { mapFiles.write(key, it) }
    }

    private fun readMask(file: File): SubjectMask? =
        if (file.exists()) SubjectMask.decode(file.readBytes()) else null

    private fun writeMask(mask: SubjectMask, target: File, key: String) {
        val partial = File(directory, "$key$PARTIAL_SUFFIX")
        partial.writeBytes(mask.encode())
        if (!partial.renameTo(target)) throw IOException("could not move ${partial.name} into place")
    }

    /** The outline maps for [entry] at its orientation's canvas, from disk only; null when none were made. */
    internal suspend fun mapsFor(entry: WallpaperEntry): OutlineMapFiles.Stored? = withContext(Dispatchers.IO) {
        val (width, height) = setter.canvasFor(entry.orientation)
        mapFiles.read(depthKey(entry, width, height))
    }

    /** Throws away the full-size cutouts but keeps every picture's answers; the outline still needs them. */
    suspend fun clearCutouts() = withContext(Dispatchers.IO) {
        RUN.withLock { directory.listFiles()?.filterNot { f -> ANSWER_SUFFIXES.any(f.name::endsWith) }?.forEach { it.delete() } }
    }

    /** Throws away every picture's outline maps, and nothing else; the outline was switched off. */
    suspend fun clearOutlineMaps() = withContext(Dispatchers.IO) {
        RUN.withLock { directory.listFiles()?.filter { OutlineMapFiles.isMapFile(it.name) }?.forEach { it.delete() } }
    }

    /** Throws away every stored answer; the effect was switched off. */
    suspend fun clear() = withContext(Dispatchers.IO) {
        RUN.withLock { directory.listFiles()?.forEach { it.delete() } }
    }

    private companion object {
        const val TAG = "SubjectSegmenter"
        const val DIRECTORY = "depth"
        const val IMAGE_SUFFIX = ".png"
        const val BACKGROUND_SUFFIX = ".wall.png"
        const val NONE_SUFFIX = ".none"
        const val MASK_SUFFIX = ".mask"

        /** Longest first: `.wall.png`, `.field.png` and `.order.png` also end in `.png`. */
        val SUFFIXES = listOf(
            BACKGROUND_SUFFIX, OutlineMapFiles.FIELD_SUFFIX, OutlineMapFiles.ORDER_SUFFIX, IMAGE_SUFFIX,
            OutlineMapFiles.CENTER_SUFFIX, NONE_SUFFIX, MASK_SUFFIX, PARTIAL_SUFFIX,
        )

        /** What a picture's model run leaves behind; kept for every picture, not only the one on the wall. */
        val ANSWER_SUFFIXES = listOf(
            MASK_SUFFIX, NONE_SUFFIX, OutlineMapFiles.FIELD_SUFFIX, OutlineMapFiles.ORDER_SUFFIX, OutlineMapFiles.CENTER_SUFFIX,
        )
        const val PARTIAL_SUFFIX = ".tmp"

        /** One segmentation at a time across the process; see [cutoutFor]. */
        val RUN = Mutex()

        /** Depth keys whose map build ran out of memory in this process; only touched under [RUN]. */
        val MAPS_OUT_OF_MEMORY = mutableSetOf<String>()
        const val PNG_QUALITY = 100
    }
}

/** Whether a picture still needs the model or its maps; a picture without a subject never does. */
internal fun needsPreparing(hasNoSubject: Boolean, hasMask: Boolean, hasMaps: Boolean, wantMaps: Boolean): Boolean =
    !hasNoSubject && !(hasMask && (!wantMaps || hasMaps))
