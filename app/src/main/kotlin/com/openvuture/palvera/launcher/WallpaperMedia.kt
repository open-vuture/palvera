package com.openvuture.palvera.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import android.webkit.MimeTypeMap
import com.openvuture.palvera.data.WallpaperKind
import com.openvuture.palvera.data.WallpaperOrientation
import java.io.IOException

data class WallpaperCandidate(
    val uri: Uri,
    val kind: WallpaperKind,
    /** The orientation its own shape suggests; the user may still put it in the other one. */
    val shapedFor: WallpaperOrientation,
    /** The extension it is kept under, `mp4` or `webm` for a video. */
    val extension: String,
)

/** Kind and shape of a picked file without a full decode; null if neither picture nor playable video. */
class WallpaperMedia(private val context: Context) {

    fun inspect(uri: Uri): WallpaperCandidate? = try {
        val extension = extensionOf(uri)
        when (WallpaperFileKinds.kindOf("file.$extension")) {
            WallpaperKind.Live -> videoSize(uri)?.let { (width, height) ->
                WallpaperCandidate(uri, WallpaperKind.Live, WallpaperOrientation.of(width, height), extension)
            }
            // A picture the shelves do not take (GIF, BMP ...) is still imported, as a JPEG.
            else -> pictureSize(uri)?.let { (width, height) ->
                WallpaperCandidate(uri, WallpaperKind.Static, WallpaperOrientation.of(width, height), extension)
            }
        }
    } catch (e: IOException) {
        Log.w(TAG, "cannot read $uri to sort it", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "no longer allowed to read $uri to sort it", e)
        null
    }

    fun preview(candidate: WallpaperCandidate, longestEdge: Int): Bitmap? = try {
        when (candidate.kind) {
            WallpaperKind.Live -> firstFrame(candidate.uri, longestEdge)
            WallpaperKind.Static -> samplePicture(candidate.uri, longestEdge)
        }
    } catch (e: IOException) {
        Log.w(TAG, "cannot preview ${candidate.uri}", e)
        null
    } catch (e: SecurityException) {
        Log.w(TAG, "no longer allowed to preview ${candidate.uri}", e)
        null
    }

    private fun samplePicture(uri: Uri, longestEdge: Int): Bitmap? = decodeSampled(context.contentResolver, uri, longestEdge)

    fun extensionOf(uri: Uri): String =
        context.contentResolver.getType(uri)
            ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            ?: uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()

    /** First frame at most [longestEdge], rotated as it plays; the library's still for the video. */
    fun firstFrame(uri: Uri, longestEdge: Int): Bitmap? = withRetriever(uri) { retriever ->
        val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return@withRetriever null
        val scale = longestEdge.toFloat() / maxOf(frame.width, frame.height).coerceAtLeast(1)
        if (scale >= 1f) return@withRetriever frame
        Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt().coerceAtLeast(1), (frame.height * scale).toInt().coerceAtLeast(1), true)
            .also { if (it !== frame) frame.recycle() }
    }

    /** Width and height as the video plays, its rotation tag applied. */
    private fun videoSize(uri: Uri): Pair<Int, Int>? = withRetriever(uri) { retriever ->
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (width == null || height == null || width <= 0 || height <= 0) return@withRetriever null
        if (rotation % HALF_TURN == QUARTER_TURN) height to width else width to height
    }

    /** Size as shown: API 28+ samples via ImageDecoder (EXIF-rotated), below it plain bounds, as stored. */
    private fun pictureSize(uri: Uri): Pair<Int, Int>? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val sample = ImageDecoder.decodeBitmap(source) { decoder, _, _ -> decoder.setTargetSampleSize(PROBE_SAMPLE) }
            return (sample.width to sample.height).also { sample.recycle() }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        return bounds.outWidth to bounds.outHeight
    }

    private fun <T> withRetriever(uri: Uri, read: (MediaMetadataRetriever) -> T?): T? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            read(retriever)
        } catch (e: RuntimeException) {
            // The retriever reports a file it cannot parse as IllegalArgumentException or RuntimeException.
            Log.w(TAG, "cannot read the video $uri", e)
            null
        } finally {
            retriever.release()
        }
    }

    private companion object {
        const val TAG = "WallpaperMedia"
        const val PROBE_SAMPLE = 16
        const val QUARTER_TURN = 90
        const val HALF_TURN = 180
    }
}
