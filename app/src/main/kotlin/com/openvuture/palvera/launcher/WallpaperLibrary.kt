package com.openvuture.palvera.launcher

import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.neededSourceEdge
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/** Copied, not referenced: picker URIs lose their grant on restart; copies are ~2x screen size. */
class WallpaperLibrary(private val context: Context) {

    private val directory: File
        get() = File(context.filesDir, DIRECTORY).apply { mkdirs() }

    /** The picture, or for a video its first frame: what every still view of the entry shows. */
    fun fileFor(id: String): File = File(directory, "$id$EXTENSION")

    fun videoFileFor(id: String): File? = VIDEO_EXTENSIONS.map { File(directory, "$id.$it") }.firstOrNull { it.exists() }

    private val media = WallpaperMedia(context)

    private fun nameFileFor(id: String): File = File(directory, "$id$NAME_EXTENSION")

    /** Null for pictures imported before names were kept. */
    fun nameOf(id: String): String? = try {
        nameFileFor(id).takeIf { it.exists() }?.readText()?.ifBlank { null }
    } catch (e: IOException) {
        Log.w(TAG, "cannot read the name of the picture $id", e)
        null
    }

    /** Null rather than throwing, so one broken file in a multi-pick costs only that file. */
    suspend fun import(uri: Uri, name: String? = null): String? = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().replace("-", "")
        val target = fileFor(id)

        try {
            val bitmap = decode(uri, longestEdge = storageEdge()) ?: return@withContext null
            storeStill(id, bitmap, uri, name)
            id
        } catch (e: IOException) {
            Log.w(TAG, "cannot copy the picked picture $uri", e)
            target.delete()
            null
        } catch (e: SecurityException) {
            // The picker's grant is short-lived; it can be gone by the time this runs.
            Log.w(TAG, "no longer allowed to read $uri", e)
            target.delete()
            null
        }
    }

    /** Copies the video whole, with its first frame beside it as the still. */
    suspend fun importVideo(uri: Uri, extension: String, name: String? = null): String? = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().replace("-", "")
        val video = File(directory, "$id.$extension")
        var stored = false

        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("cannot open $uri")
            input.use { stream -> video.outputStream().use { stream.copyTo(it) } }
            val frame = media.firstFrame(Uri.fromFile(video), storageEdge()) ?: throw IOException("no frame in $uri")
            storeStill(id, frame, uri, name)
            stored = true
            id
        } catch (e: IOException) {
            Log.w(TAG, "cannot copy the picked video $uri", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "no longer allowed to read $uri", e)
            null
        } finally {
            // Also on cancellation, which no catch sees: a half copy is never left behind.
            if (!stored) {
                video.delete()
                fileFor(id).delete()
            }
        }
    }

    private fun storeStill(id: String, bitmap: Bitmap, uri: Uri, name: String?) {
        try {
            fileFor(id).outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, out) }
        } finally {
            bitmap.recycle()
        }
        if (name != null) nameFileFor(id).writeText(name) else keepName(id, uri)
    }

    suspend fun load(id: String, longestEdge: Int): Bitmap? = withContext(Dispatchers.IO) {
        val file = fileFor(id)
        if (!file.exists()) return@withContext null

        try {
            decode(Uri.fromFile(file), longestEdge)
        } catch (e: IOException) {
            Log.w(TAG, "cannot read the stored picture $id", e)
            null
        }
    }

    /** [entry]'s picture at just the size [cropWindow] needs to fill [width] x [height], zoom included. */
    suspend fun loadFor(entry: WallpaperEntry, width: Int, height: Int): Bitmap? = withContext(Dispatchers.IO) {
        val file = fileFor(entry.id)
        if (!file.exists()) return@withContext null

        try {
            decodeSampled(context.contentResolver, Uri.fromFile(file), drawable = true) { sourceWidth, sourceHeight ->
                neededSourceEdge(sourceWidth, sourceHeight, width, height, entry)
            }
        } catch (e: IOException) {
            Log.w(TAG, "cannot read the stored picture ${entry.id}", e)
            null
        }
    }

    fun delete(id: String) {
        if (!fileFor(id).delete()) Log.w(TAG, "could not delete the picture $id in ${directory.path}")
        videoFileFor(id)?.delete()
        nameFileFor(id).delete()
        File(directory, "$id$LEGACY_LINK_EXTENSION").delete()
    }

    /** Deletes the old `.source` links to `/Palvera/Wallpaper`. Blocking. */
    fun removeLegacyLinks() {
        directory.listFiles { file -> file.name.endsWith(LEGACY_LINK_EXTENSION) }?.forEach { it.delete() }
    }

    /** A name is a nicety: failing to read or keep it never costs the picture already stored. */
    private fun keepName(id: String, uri: Uri) {
        try {
            displayName(uri)?.let { nameFileFor(id).writeText(it) }
        } catch (e: IOException) {
            Log.w(TAG, "cannot keep the name of the picture $id", e)
            nameFileFor(id).delete()
        } catch (e: SecurityException) {
            Log.w(TAG, "no longer allowed to read the name of $uri", e)
        }
    }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }?.substringBeforeLast('.')?.ifBlank { null }

    /** Mutable, because the setter draws it into a canvas. */
    private fun decode(uri: Uri, longestEdge: Int): Bitmap? =
        decodeSampled(context.contentResolver, uri, longestEdge, drawable = true)

    /** Twice the display's longest side; not getDesiredMinimumWidth, which can be far larger. */
    private fun storageEdge(): Int {
        val metrics = context.resources.displayMetrics
        val longest = maxOf(metrics.widthPixels, metrics.heightPixels)

        return longest.coerceAtLeast(MINIMUM_EDGE) * STORAGE_HEADROOM
    }

    private companion object {
        const val TAG = "WallpaperLibrary"
        const val DIRECTORY = "wallpapers"
        const val EXTENSION = WallpaperEntry.STILL_EXTENSION
        const val NAME_EXTENSION = ".name"
        const val LEGACY_LINK_EXTENSION = ".source"
        val VIDEO_EXTENSIONS = WallpaperEntry.VIDEO_EXTENSIONS
        const val QUALITY = 92
        const val STORAGE_HEADROOM = 2

        /** A device that reports nothing sensible still gets a usable copy. */
        const val MINIMUM_EDGE = 1080
    }
}
