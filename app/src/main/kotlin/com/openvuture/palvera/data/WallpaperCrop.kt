package com.openvuture.palvera.data

import kotlin.math.roundToInt

/** Source and destination differ whenever the picture does not cover the screen (letterbox). */
data class CropWindow(val source: PixelRect, val destination: PixelRect) {

    fun hasLetterbox(screen: PixelRect): Boolean = destination != screen
}

data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    companion object {
        fun ofSize(width: Int, height: Int) = PixelRect(0, 0, width, height)
    }
}

/** Spare picture is cropped, spare screen gets a band; zoom crosses over per axis. */
fun cropWindow(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
    entry: WallpaperEntry,
): CropWindow {
    require(sourceWidth > 0 && sourceHeight > 0) { "empty picture: ${sourceWidth}x$sourceHeight" }
    require(targetWidth > 0 && targetHeight > 0) { "empty screen: ${targetWidth}x$targetHeight" }

    val horizontalRatio = targetWidth.toFloat() / sourceWidth
    val verticalRatio = targetHeight.toFloat() / sourceHeight

    val (scaleX, scaleY) = when (entry.fit) {
        WallpaperFit.Fill -> maxOf(horizontalRatio, verticalRatio)
            .let { it to it }

        WallpaperFit.Fit -> minOf(horizontalRatio, verticalRatio)
            .let { it to it }

        // The one fit that scales the axes independently, which is what distorting means.
        WallpaperFit.Stretch -> horizontalRatio to verticalRatio
    }

    val horizontal = resolveAxis(sourceWidth, targetWidth, scaleX * entry.zoom, entry.offsetX)
    val vertical = resolveAxis(sourceHeight, targetHeight, scaleY * entry.zoom, entry.offsetY)

    return CropWindow(
        source = PixelRect(horizontal.sourceStart, vertical.sourceStart, horizontal.sourceEnd, vertical.sourceEnd),
        destination = PixelRect(
            horizontal.targetStart,
            vertical.targetStart,
            horizontal.targetEnd,
            vertical.targetEnd,
        ),
    )
}

/** The longest edge to decode at so [cropWindow] keeps a pixel per screen pixel plus [SOURCE_MARGIN] (notes: Decode size). */
fun neededSourceEdge(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int, entry: WallpaperEntry): Int {
    val longest = maxOf(sourceWidth, sourceHeight)
    if (sourceWidth <= 0 || sourceHeight <= 0 || targetWidth <= 0 || targetHeight <= 0) return longest
    val scale = maxOf(
        displayScale(sourceWidth, sourceHeight, targetWidth, targetHeight, entry.fit),
        displayScale(sourceHeight, sourceWidth, targetWidth, targetHeight, entry.fit),
    ) * entry.zoom * SOURCE_MARGIN
    return (longest * scale).toInt().plus(1).coerceIn(1, longest)
}

private const val SOURCE_MARGIN = 1.25f

/** The larger axis scale [cropWindow] applies before zoom. */
private fun displayScale(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int, fit: WallpaperFit): Float {
    val horizontal = targetWidth.toFloat() / sourceWidth
    val vertical = targetHeight.toFloat() / sourceHeight
    return when (fit) {
        WallpaperFit.Fill, WallpaperFit.Stretch -> maxOf(horizontal, vertical)
        WallpaperFit.Fit -> minOf(horizontal, vertical)
    }
}

/** [offset] in -1..1 slides the window or the picture, whichever side has slack. */
private fun resolveAxis(sourceSize: Int, targetSize: Int, scale: Float, offset: Float): AxisWindow {
    val displayed = sourceSize * scale

    // Too much picture: the window slides across the picture and the screen is fully covered.
    if (displayed >= targetSize) {
        val (start, end) = placeWindow(sourceSize, targetSize / scale, offset)
        return AxisWindow(start, end, 0, targetSize)
    }

    // Too little: the picture slides across the screen and a band is left beside it.
    val (start, end) = placeWindow(targetSize, displayed, offset)
    return AxisWindow(0, sourceSize, start, end)
}

/** Rounds before computing slack; otherwise an empty rect crashes Canvas.drawBitmap. */
private fun placeWindow(total: Int, extent: Float, offset: Float): Pair<Int, Int> {
    val size = extent.roundToInt().coerceIn(1, total)
    val slack = total - size
    val start = (slack * (1f + offset) / 2f).roundToInt().coerceIn(0, slack)

    return start to start + size
}

private data class AxisWindow(
    val sourceStart: Int,
    val sourceEnd: Int,
    val targetStart: Int,
    val targetEnd: Int,
)
