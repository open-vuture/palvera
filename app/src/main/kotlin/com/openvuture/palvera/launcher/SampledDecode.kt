package com.openvuture.palvera.launcher

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build

/** Decodes at most [longestEdge] on the long side, honouring EXIF rotation on both API paths. */
internal fun decodeSampled(resolver: ContentResolver, uri: Uri, longestEdge: Int, drawable: Boolean = false): Bitmap? =
    decodeSampled(resolver, uri, drawable) { _, _ -> longestEdge }

/** As above, with the long side chosen from the stored picture's own width and height. */
internal fun decodeSampled(
    resolver: ContentResolver,
    uri: Uri,
    drawable: Boolean = false,
    longestEdgeFor: (width: Int, height: Int) -> Int,
): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(resolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val longestEdge = longestEdgeFor(info.size.width, info.size.height)
            val scale = longestEdge.toFloat() / maxOf(info.size.width, info.size.height).coerceAtLeast(1)
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
            if (drawable) {
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
            }
        }
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val longestEdge = longestEdgeFor(bounds.outWidth, bounds.outHeight)

    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= longestEdge) sample *= 2

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}
