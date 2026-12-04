package com.openvuture.palvera.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.cropWindow
import com.openvuture.palvera.launcher.averageColourOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Reuses the depth effect's copy when on; null for a wall Palvera did not set. */
@Composable
fun rememberHomeFrost(
    entry: WallpaperEntry?,
    depthBackground: ImageBitmap?,
    load: suspend (id: String, longestEdge: Int) -> Bitmap?,
): FrostSource? {
    val root = LocalView.current.rootView
    val window = { Rect(0f, 0f, root.width.toFloat(), root.height.toFloat()) }
    if (depthBackground != null) return remember(depthBackground, root) { FrostSource(depthBackground, window) }

    // Cropped for the display metrics so the cut matches the wall; re-read per configuration.
    val context = LocalContext.current
    val (width, height) = remember(LocalConfiguration.current) {
        val metrics = context.resources.displayMetrics
        (metrics.widthPixels / DOWNSCALE).roundToInt().coerceAtLeast(1) to
            (metrics.heightPixels / DOWNSCALE).roundToInt().coerceAtLeast(1)
    }
    var picture by remember(entry) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(entry, width, height) {
        picture = entry?.let { wall ->
            withContext(Dispatchers.Default) { load(wall.id, maxOf(width, height))?.let { cutLikeTheWall(it, wall, width, height) } }
        }
    }
    return remember(picture, root) { picture?.let { FrostSource(it, window) } }
}

/** [source] at [width] x [height] by the same crop the wallpaper setter uses, bands included. */
private fun cutLikeTheWall(source: Bitmap, entry: WallpaperEntry, width: Int, height: Int): ImageBitmap {
    val crop = cropWindow(source.width, source.height, width, height, entry)
    val cut = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    Canvas(cut).apply {
        drawColor(averageColourOf(source))
        drawBitmap(
            source,
            android.graphics.Rect(crop.source.left, crop.source.top, crop.source.right, crop.source.bottom),
            android.graphics.Rect(crop.destination.left, crop.destination.top, crop.destination.right, crop.destination.bottom),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
    }
    return cut.asImageBitmap()
}

private const val DOWNSCALE = 4f
