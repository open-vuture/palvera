package com.openvuture.palvera.launcher.depth

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A rectangle of the fitted picture in pixels; [right] and [bottom] are exclusive. */
data class CropBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** Second model pass on a crop around the subject, so it is squashed less and keeps its edges. */
object SubjectCrop {

    /** Share of the subject's size added on every side, so its edge is never at the crop's edge. */
    const val PADDING = 0.12f

    /** A crop at least this share of the picture both ways would show the model nothing new. */
    const val SKIP_SHARE = 0.85f

    /** Share of the box, along each inner edge, over which the first look hands over to the second. */
    const val BLEND_SHARE = 0.05f

    /** The finest combined grid each way; a tiny subject beyond it gains nothing visible. */
    const val MAX_GRID = 1024

    /** Padded box around the subject on a [width] x [height] picture, or null when a crop gains nothing. */
    fun boxFor(first: SubjectMask, width: Int, height: Int): CropBox? {
        val (left, top, right, bottom) = first.opaqueCellBounds() ?: return null
        // Cell bounds to pixel bounds, then padded by a share of the subject's own size.
        val x0 = left.toFloat() / first.columns * width
        val x1 = (right + 1).toFloat() / first.columns * width
        val y0 = top.toFloat() / first.rows * height
        val y1 = (bottom + 1).toFloat() / first.rows * height
        val padX = (x1 - x0) * PADDING
        val padY = (y1 - y0) * PADDING
        val box = CropBox(
            left = max(0, (x0 - padX).roundToInt()),
            top = max(0, (y0 - padY).roundToInt()),
            right = min(width, (x1 + padX).roundToInt()),
            bottom = min(height, (y1 + padY).roundToInt()),
        )
        val nearlyAll = box.width >= width * SKIP_SHARE && box.height >= height * SKIP_SHARE
        return if (nearlyAll || box.width < 2 || box.height < 2) null else box
    }

    /** One mask: [second] inside [box], [first] outside, blended along the box edge. */
    fun combine(first: SubjectMask, second: SubjectMask, box: CropBox, width: Int, height: Int): SubjectMask {
        val columns = gridEdge(second.columns, width, box.width, first.columns)
        val rows = gridEdge(second.rows, height, box.height, first.rows)
        val values = FloatArray(columns * rows)
        for (cy in 0 until rows) {
            val v = (cy + HALF) / rows
            val py = v * height
            for (cx in 0 until columns) {
                val u = (cx + HALF) / columns
                val px = u * width
                val outer = first.sample(u, v)
                val trust = secondTrust(box, px, py, width, height)
                values[cy * columns + cx] = if (trust <= 0f) {
                    outer
                } else {
                    outer + (second.sample((px - box.left) / box.width, (py - box.top) / box.height) - outer) * trust
                }
            }
        }
        return SubjectMask(columns, rows, values)
    }

    /** Weight of the second look at a pixel, faded at inner box edges so parts do not end in a cut. */
    private fun secondTrust(box: CropBox, px: Float, py: Float, width: Int, height: Int): Float {
        if (px < box.left || px >= box.right || py < box.top || py >= box.bottom) return 0f
        val bandX = box.width * BLEND_SHARE
        val bandY = box.height * BLEND_SHARE
        var trust = 1f
        if (box.left > 0) trust = min(trust, (px - box.left) / bandX)
        if (box.right < width) trust = min(trust, (box.right - px) / bandX)
        if (box.top > 0) trust = min(trust, (py - box.top) / bandY)
        if (box.bottom < height) trust = min(trust, (box.bottom - py) / bandY)
        return trust.coerceIn(0f, 1f)
    }

    /** Cells along one axis so the box keeps [secondCells] of them, never coarser than the first look. */
    private fun gridEdge(secondCells: Int, extent: Int, boxExtent: Int, firstCells: Int): Int =
        (secondCells.toFloat() * extent / boxExtent).roundToInt().coerceIn(firstCells, max(firstCells, MAX_GRID))

    private const val HALF = 0.5f
}
