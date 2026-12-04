package com.openvuture.palvera.launcher

import android.os.Build
import com.openvuture.palvera.data.WallpaperKind

/** Hidden files and names with a line break are neither picture nor video. */
object WallpaperFileKinds {

    fun kindOf(fileName: String): WallpaperKind? {
        if (fileName.startsWith('.') || '\n' in fileName) return null
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            in DECODER_ONLY -> WallpaperKind.Static.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.P }
            in PICTURES -> WallpaperKind.Static
            in VIDEOS -> WallpaperKind.Live
            else -> null
        }
    }

    private val PICTURES = setOf("jpg", "jpeg", "png", "webp")
    private val VIDEOS = setOf("mp4", "webm")

    /** Formats only `ImageDecoder` (API 28) reads; `BitmapFactory` below it fails on them. */
    private val DECODER_ONLY = setOf("heic", "heif")
}
