package com.openvuture.palvera.launcher.depth

import com.openvuture.palvera.launcher.smoothstep
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Adds glow the model leaves out (smoke, flames) when bright, large and near the subject. */
object GlowReach {

    /** Per pixel glow alpha 0..1; luminance is the brightest channel, subject the model's cutout. */
    fun alpha(luminance: FloatArray, width: Int, height: Int, subject: BooleanArray): FloatArray {
        require(luminance.size == width * height && subject.size == width * height) { "grids differ in size" }
        val excess = excessOverBackground(luminance, width, height)
        val glowing = BooleanArray(luminance.size) { excess[it] > GLOW_EXCESS && luminance[it] > GLOW_LUMINANCE && !subject[it] }
        val patches = label(glowing, width, height)
        val joined = joinWithinReach(patches, subject, width, height)

        val alpha = FloatArray(luminance.size) { i ->
            if (patches.of[i] > 0 && joined[patches.of[i]]) smoothstep(excess[i], ALPHA_LOW, ALPHA_HIGH) else 0f
        }
        return softened(alpha, width, height)
    }

    /** Median of a 4x smaller picture as background: box mean lifted thin lines, full median too slow. */
    internal fun excessOverBackground(luminance: FloatArray, width: Int, height: Int): FloatArray {
        val coarseWidth = max(1, width / COARSE)
        val coarseHeight = max(1, height / COARSE)
        val coarse = FloatArray(coarseWidth * coarseHeight) { i ->
            val cx = i % coarseWidth
            val cy = i / coarseWidth
            var sum = 0f
            var count = 0
            for (y in cy * COARSE until min(height, (cy + 1) * COARSE)) for (x in cx * COARSE until min(width, (cx + 1) * COARSE)) {
                sum += luminance[y * width + x]
                count++
            }
            if (count == 0) 0f else sum / count
        }
        val background = median(coarse, coarseWidth, coarseHeight, MEDIAN_RADIUS)
        return FloatArray(luminance.size) { i ->
            val x = i % width
            val y = i / width
            luminance[i] - bilinear(background, coarseWidth, coarseHeight, (x + 0.5f) / COARSE - 0.5f, (y + 0.5f) / COARSE - 0.5f)
        }
    }

    private class Patches(val of: IntArray, val sizes: IntArray)

    /** Eight-connected patches of [on], numbered from 1; 0 is off. */
    private fun label(on: BooleanArray, width: Int, height: Int): Patches {
        val of = IntArray(on.size)
        val sizes = mutableListOf(0)
        val stack = IntArray(on.size)
        for (start in on.indices) {
            if (!on[start] || of[start] != 0) continue
            val id = sizes.size
            var top = 0
            var size = 0
            stack[top++] = start
            of[start] = id
            while (top > 0) {
                val at = stack[--top]
                size++
                val x = at % width
                val y = at / width
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx !in 0 until width || ny !in 0 until height) continue
                    val next = ny * width + nx
                    if (on[next] && of[next] == 0) {
                        of[next] = id
                        stack[top++] = next
                    }
                }
            }
            sizes += size
        }
        return Patches(of, sizes.toIntArray())
    }

    /** Small pieces join only next to joined glow, or rock highlights chain on from the subject. */
    private fun joinWithinReach(patches: Patches, subject: BooleanArray, width: Int, height: Int): BooleanArray {
        val joined = BooleanArray(patches.sizes.size)
        val minSize = (MIN_PATCH_SHARE * width * height).roundToInt().coerceAtLeast(1)
        val minPieceSize = (MIN_PIECE_SHARE * width * height).roundToInt().coerceAtLeast(1)
        val reach = REACH * width
        val pieceReach = PIECE_REACH * width
        // Subject distances are fixed, so they are computed once and min-combined with joined glow.
        val subjectDistance = distanceTo(subject, width, height)
        val acceptedGlow = BooleanArray(subject.size)
        var nearest = nearestPerPatch(subjectDistance, patches)
        var nearestGlow = FloatArray(patches.sizes.size) { Float.MAX_VALUE }
        repeat(MAX_ROUNDS) {
            var grew = false
            for (id in 1 until patches.sizes.size) {
                if (joined[id]) continue
                val size = patches.sizes[id]
                val large = size >= minSize && nearest[id] <= reach
                val piece = size >= minPieceSize && nearestGlow[id] <= pieceReach
                if (!large && !piece) continue
                joined[id] = true
                grew = true
            }
            if (!grew) return joined
            for (i in acceptedGlow.indices) if (patches.of[i] > 0 && joined[patches.of[i]]) acceptedGlow[i] = true
            val glowDistance = distanceTo(acceptedGlow, width, height)
            nearestGlow = nearestPerPatch(glowDistance, patches)
            nearest = nearestPerPatch(FloatArray(glowDistance.size) { min(subjectDistance[it], glowDistance[it]) }, patches)
        }
        return joined
    }

    private fun nearestPerPatch(distance: FloatArray, patches: Patches): FloatArray {
        val nearest = FloatArray(patches.sizes.size) { Float.MAX_VALUE }
        for (i in distance.indices) {
            val id = patches.of[i]
            if (id > 0) nearest[id] = min(nearest[id], distance[i])
        }
        return nearest
    }

    /** Distance to the nearest true cell, in cells: a two-pass chamfer, close enough to Euclid. */
    internal fun distanceTo(cells: BooleanArray, width: Int, height: Int): FloatArray {
        val far = (width + height).toFloat() * 2
        val d = FloatArray(cells.size) { if (cells[it]) 0f else far }
        fun relax(i: Int, x: Int, y: Int, dx: Int, dy: Int, step: Float) {
            val nx = x + dx
            val ny = y + dy
            if (nx in 0 until width && ny in 0 until height) d[i] = min(d[i], d[ny * width + nx] + step)
        }
        for (y in 0 until height) for (x in 0 until width) {
            val i = y * width + x
            relax(i, x, y, -1, 0, STRAIGHT)
            relax(i, x, y, 0, -1, STRAIGHT)
            relax(i, x, y, -1, -1, DIAGONAL)
            relax(i, x, y, 1, -1, DIAGONAL)
        }
        for (y in height - 1 downTo 0) for (x in width - 1 downTo 0) {
            val i = y * width + x
            relax(i, x, y, 1, 0, STRAIGHT)
            relax(i, x, y, 0, 1, STRAIGHT)
            relax(i, x, y, 1, 1, DIAGONAL)
            relax(i, x, y, -1, 1, DIAGONAL)
        }
        return d
    }

    private fun median(values: FloatArray, width: Int, height: Int, radius: Int): FloatArray {
        val window = FloatArray((radius * 2 + 1) * (radius * 2 + 1))
        return FloatArray(values.size) { i ->
            val x = i % width
            val y = i / width
            var count = 0
            for (ny in max(0, y - radius)..min(height - 1, y + radius)) for (nx in max(0, x - radius)..min(width - 1, x + radius)) {
                window[count++] = values[ny * width + nx]
            }
            window.sort(0, count)
            window[count / 2]
        }
    }

    /** A three by three average: the patch edges fade over a pixel instead of stepping. */
    private fun softened(alpha: FloatArray, width: Int, height: Int): FloatArray = FloatArray(alpha.size) { i ->
        val x = i % width
        val y = i / width
        var sum = 0f
        var count = 0
        for (ny in max(0, y - 1)..min(height - 1, y + 1)) for (nx in max(0, x - 1)..min(width - 1, x + 1)) {
            sum += alpha[ny * width + nx]
            count++
        }
        sum / count
    }

    /** The value at a fractional cell of a [width] x [height] grid, edges held. */
    fun bilinear(values: FloatArray, width: Int, height: Int, gx: Float, gy: Float): Float {
        val x = gx.coerceIn(0f, (width - 1).toFloat())
        val y = gy.coerceIn(0f, (height - 1).toFloat())
        val left = x.toInt()
        val top = y.toInt()
        val right = min(left + 1, width - 1)
        val bottom = min(top + 1, height - 1)
        val fx = x - left
        val fy = y - top
        val upper = values[top * width + left] + (values[top * width + right] - values[top * width + left]) * fx
        val lower = values[bottom * width + left] + (values[bottom * width + right] - values[bottom * width + left]) * fx
        return upper + (lower - upper) * fy
    }

    /** The glow grid is this much smaller than the fitted picture, each way. */
    const val SCALE = 4

    private const val COARSE = 4
    private const val MEDIAN_RADIUS = 3
    private const val GLOW_EXCESS = 0.15f
    private const val GLOW_LUMINANCE = 0.6f
    private const val ALPHA_LOW = 0.1f
    private const val ALPHA_HIGH = 0.35f

    /** A patch smaller than this share of the picture is a sparkle, not smoke or a glow. */
    private const val MIN_PATCH_SHARE = 0.001f

    /** How far from the subject a glowing patch may start, as a share of the picture's width. */
    private const val REACH = 0.12f

    /** Caps distance passes so a field of lights cannot cost hundreds of them. */
    private const val MAX_ROUNDS = 32

    /** A piece of a trail that joins only next to glow that already joined; see [joinWithinReach]. */
    private const val MIN_PIECE_SHARE = 0.0002f

    /** How close such a piece must be to joined glow, as a share of the picture's width. */
    private const val PIECE_REACH = 0.03f

    private const val STRAIGHT = 1f
    private const val DIAGONAL = 1.4142f
}
