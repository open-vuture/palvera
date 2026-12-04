package com.openvuture.palvera.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.cropWindow
import com.openvuture.palvera.launcher.averageColourOf

/** Uses the setter's cropWindow so the preview and the wallpaper cannot disagree. */
@Composable
fun CroppedWallpaper(picture: Bitmap?, entry: WallpaperEntry, modifier: Modifier = Modifier) {
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val image = remember(picture) { picture?.asImageBitmap() }

    // A 1x1 scale of the picture, which is what its mean colour is. Cheap, but not per frame.
    val band = remember(picture) { picture?.let { Color(averageColourOf(it)) } }

    Canvas(modifier = modifier) {
        if (image == null) {
            drawRect(color = empty)
            return@Canvas
        }

        val window = cropWindow(
            sourceWidth = image.width,
            sourceHeight = image.height,
            targetWidth = size.width.toInt().coerceAtLeast(1),
            targetHeight = size.height.toInt().coerceAtLeast(1),
            entry = entry,
        )

        drawRect(color = band ?: empty)
        drawImage(
            image = image,
            srcOffset = IntOffset(window.source.left, window.source.top),
            srcSize = IntSize(window.source.width, window.source.height),
            dstOffset = IntOffset(window.destination.left, window.destination.top),
            dstSize = IntSize(window.destination.width, window.destination.height),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/** A stored picture, read off the disk once per id and size. */
@Composable
fun rememberWallpaperThumbnail(
    id: String,
    longestEdge: Int,
    load: suspend (String, Int) -> Bitmap?,
): Bitmap? {
    var picture by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(id, longestEdge) { picture = load(id, longestEdge) }
    return picture
}
