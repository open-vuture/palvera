package com.openvuture.palvera.launcher.live

import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One step of the ASCII change: a cell's size in px and the grid of cells that covers the surface. */
internal data class AsciiLevel(val cellWidth: Int, val cellHeight: Int, val columns: Int, val rows: Int)

/** The glyphs and grids of the ASCII change, after Velumeron's assets/scripts/ascii-art.py. */
internal object AsciiGrid {
    const val RAMP = " .:-=+itvxzcunoaYXZO0Q8&%#B@$"
    const val LINES = "-/|\\"

    /** Index 0 is the space: an empty cell. */
    const val GLYPHS = RAMP + LINES
    const val STEPS = 5

    /** A cell's height over its width. */
    private const val CELL_ASPECT = 1.8

    /** Each coarser step's cell is this much wider than the next finer one. */
    private const val STEP_FACTOR = 1.7

    fun level(width: Int, height: Int, cell: Double): AsciiLevel {
        val cellWidth = max(MIN_CELL, Math.rint(cell).toInt())
        val cellHeight = Math.rint(cellWidth * CELL_ASPECT).toInt()
        return AsciiLevel(cellWidth, cellHeight, ceil(width.toDouble() / cellWidth).toInt(), ceil(height.toDouble() / cellHeight).toInt())
    }

    /** Coarse to fine; [maxCellWidth] keeps a level's row of glyphs inside the GPU's largest texture. */
    fun levels(width: Int, height: Int, fineCell: Double, maxCellWidth: Int = Int.MAX_VALUE): List<AsciiLevel> =
        (STEPS - 1 downTo 0).map { level(width, height, min(fineCell * STEP_FACTOR.pow(it), maxCellWidth.toDouble())) }

    private const val MIN_CELL = 4
}

/** Per level, coarse to fine, three blocks of rows: glyph colour; R glyph index, G settle order; the picture's colour. */
internal class AsciiSheet(val width: Int, val height: Int, val argb: IntArray)

internal object AsciiCells {

    /** [subject] is 1 inside, covering the same screen as [pixels]; without it the order starts at the centre. */
    @Suppress("LongParameterList")
    fun sheet(
        pixels: IntArray,
        width: Int,
        height: Int,
        levels: List<AsciiLevel>,
        subject: FloatArray? = null,
        subjectWidth: Int = 0,
        subjectHeight: Int = 0,
    ): AsciiSheet {
        val sheetWidth = levels.maxOf { it.columns }
        val sheetHeight = levels.sumOf { 3 * it.rows }
        val out = IntArray(sheetWidth * sheetHeight) { OPAQUE }
        var top = 0
        for (level in levels) {
            val cells = analyse(pixels, width, height, level)
            val tone = toneOf(cells.lum)
            val glyph = glyphsOf(cells, tone)
            val colour = glow(cells, tone, glyph)
            val sub = subject?.let { boxShrink(it, subjectWidth, subjectHeight, level.columns, level.rows) }
                ?: FloatArray(level.columns * level.rows)
            val order = sharpenOrder(sub, level)
            val rows = level.rows
            for (row in 0 until rows) {
                for (column in 0 until level.columns) {
                    val i = row * level.columns + column
                    out[(top + row) * sheetWidth + column] = colour[i]
                    out[(top + rows + row) * sheetWidth + column] = rgb(glyph[i], order[i], 0)
                    out[(top + 2 * rows + row) * sheetWidth + column] =
                        rgb(byteOf(cells.r[i]), byteOf(cells.g[i]), byteOf(cells.b[i]))
                }
            }
            top += 3 * rows
        }
        return AsciiSheet(sheetWidth, sheetHeight, out)
    }

    /** Per cell: colour, brightness, edge (1 = among the strongest 5 %) and the edge's line angle. */
    private class Cells(
        val r: FloatArray,
        val g: FloatArray,
        val b: FloatArray,
        val lum: FloatArray,
        val edge: FloatArray,
        val angle: FloatArray,
    )

    private fun analyse(pixels: IntArray, width: Int, height: Int, level: AsciiLevel): Cells {
        val cols = level.columns
        val rows = level.rows
        val (r, g, b) = boxResize(pixels, width, height, level, cols, rows)
        val lum = FloatArray(cols * rows) { luminance(r[it], g[it], b[it]) }
        // Edges at twice the grid, the gradient corrected for the tall cell.
        val w2 = cols * 2
        val h2 = rows * 2
        val (rh, gh, bh) = boxResize(pixels, width, height, level, w2, h2)
        val lumHi = box3(box3(FloatArray(w2 * h2) { luminance(rh[it], gh[it], bh[it]) }, w2, h2), w2, h2)
        fun at(x: Int, y: Int) = lumHi[y.coerceIn(0, h2 - 1) * w2 + x.coerceIn(0, w2 - 1)]
        val aspect = level.cellHeight.toFloat() / level.cellWidth
        val edge = FloatArray(cols * rows)
        val gxPick = FloatArray(cols * rows)
        val gyPick = FloatArray(cols * rows)
        for (row in 0 until rows) {
            for (column in 0 until cols) {
                val i = row * cols + column
                edge[i] = -1f
                // The strongest of the cell's four sub-samples, with its direction.
                for (sub in 0 until SUBS) {
                    val y = row * 2 + sub / 2
                    val x = column * 2 + sub % 2
                    val gx = (at(x + 1, y - 1) + 2 * at(x + 1, y) + at(x + 1, y + 1)) - (at(x - 1, y - 1) + 2 * at(x - 1, y) + at(x - 1, y + 1))
                    val gy = ((at(x - 1, y + 1) + 2 * at(x, y + 1) + at(x + 1, y + 1)) - (at(x - 1, y - 1) + 2 * at(x, y - 1) + at(x + 1, y - 1))) / aspect
                    val magnitude = hypot(gx, gy)
                    if (magnitude > edge[i]) {
                        edge[i] = magnitude
                        gxPick[i] = gx
                        gyPick[i] = gy
                    }
                }
            }
        }
        val e95 = quantile(edge, EDGE_QUANTILE).takeIf { it != 0f } ?: 1f
        for (i in edge.indices) edge[i] = min(1f, edge[i] / e95)
        val angle = FloatArray(cols * rows) { i ->
            Math.toDegrees(atan2(-gxPick[i].toDouble(), -gyPick[i].toDouble())).toFloat().mod(HALF_TURN)
        }
        return Cells(r, g, b, lum, edge, angle)
    }

    /** Tone from the picture's own 1st..99th brightness percentile: contrast kept, nothing flattened. */
    private fun toneOf(lum: FloatArray): FloatArray {
        val lo = quantile(lum, TONE_LOW)
        val hi = max(quantile(lum, TONE_HIGH), lo + TONE_MIN_SPAN)
        return FloatArray(lum.size) { ((lum[it] - lo) / (hi - lo)).coerceIn(0f, 1f) }
    }

    private fun glyphsOf(cells: Cells, tone: FloatArray): IntArray {
        val n = AsciiGrid.RAMP.length
        return IntArray(tone.size) { i ->
            val ramp = Math.rint(tone[i] * (n - 1.0)).toInt().coerceIn(1, n - 1)
            val a = cells.angle[i]
            val line = when {
                a < LINE_A || a >= LINE_D -> 0
                a < LINE_B -> 1
                a < LINE_C -> 2
                else -> 3
            }
            when {
                tone[i] < EMPTY_TONE -> 0
                cells.edge[i] >= 1f && tone[i] > LINE_TONE -> n + line
                else -> ramp
            }
        }
    }

    /** Colours pushed toward full saturation at the tone's brightness; near-black keeps its grey, so noise does not turn into hue. */
    private fun glow(cells: Cells, tone: FloatArray, glyph: IntArray): IntArray = IntArray(tone.size) { i ->
        if (glyph[i] == 0) return@IntArray OPAQUE
        val r = cells.r[i]
        val g = cells.g[i]
        val b = cells.b[i]
        val top = max(r, max(g, b))
        val sat = SATURATION * ((top - GREY_FLOOR) / GREY_SPAN).coerceIn(0f, 1f)
        val mean = (r + g + b) / 3f
        val cr = mean + (r - mean) * sat
        val cg = mean + (g - mean) * sat
        val cb = mean + (b - mean) * sat
        val light = LIGHT_BASE + LIGHT_GAIN * sqrt(tone[i])
        val k = light / max(max(cr, max(cg, cb)), MIN_DIVISOR)
        rgb(byteOf(cr * k), byteOf(cg * k), byteOf(cb * k))
    }

    /** Per cell, when it sharpens (0..255): the subject first, then outward, roughened; as an even rank. */
    private fun sharpenOrder(subject: FloatArray, level: AsciiLevel): IntArray {
        val cols = level.columns
        val rows = level.rows
        var cx = cols / 2.0
        var cy = rows / 2.0
        var count = 0
        var sx = 0.0
        var sy = 0.0
        for (i in subject.indices) {
            if (subject[i] > HALF) {
                sx += i % cols
                sy += i / cols
                count++
            }
        }
        if (count > 0) {
            cx = sx / count
            cy = sy / count
        }
        val aspect = level.cellHeight.toDouble() / level.cellWidth
        val reach = hypot(max(cx, cols - cx), max(cy, rows - cy) * aspect)
        val raw = DoubleArray(cols * rows) { i ->
            val x = (i % cols).toDouble()
            val y = (i / cols).toDouble()
            val d = hypot(x - cx, (y - cy) * aspect) / reach
            val base = if (subject[i] > HALF) INSIDE_REACH * d else OUTSIDE_START + OUTSIDE_REACH * d
            base * ORDER_BASE + hash2(x * ROUGH_X, y * ROUGH_Y) * ORDER_ROUGH
        }
        // As a rank, evenly spread over 0..1: area grows with the square of the distance.
        val sorted = raw.indices.sortedWith(compareBy { raw[it] })
        val order = IntArray(raw.size)
        val last = max(raw.size - 1, 1).toDouble()
        sorted.forEachIndexed { rank, index -> order[index] = Math.rint(rank / last * BYTE).toInt() }
        return order
    }

    /** An area average of the screen, extended by its own edge to whole cells, down to [outW] x [outH]. */
    private fun boxResize(pixels: IntArray, width: Int, height: Int, level: AsciiLevel, outW: Int, outH: Int): Triple<FloatArray, FloatArray, FloatArray> {
        val across = taps(level.columns * level.cellWidth, outW, width)
        val down = taps(level.rows * level.cellHeight, outH, height)
        // Across first, on the screen's own rows.
        val rowR = FloatArray(outW * height)
        val rowG = FloatArray(outW * height)
        val rowB = FloatArray(outW * height)
        for (y in 0 until height) {
            val base = y * width
            for (o in 0 until outW) {
                var r = 0f
                var g = 0f
                var b = 0f
                val sources = across.sources[o]
                val weights = across.weights[o]
                for (k in sources.indices) {
                    val p = pixels[base + sources[k]]
                    val w = weights[k]
                    r += (p shr RED and BYTE_MASK) * w
                    g += (p shr GREEN and BYTE_MASK) * w
                    b += (p and BYTE_MASK) * w
                }
                rowR[y * outW + o] = r
                rowG[y * outW + o] = g
                rowB[y * outW + o] = b
            }
        }
        val outR = FloatArray(outW * outH)
        val outG = FloatArray(outW * outH)
        val outB = FloatArray(outW * outH)
        for (o in 0 until outH) {
            val sources = down.sources[o]
            val weights = down.weights[o]
            for (x in 0 until outW) {
                var r = 0f
                var g = 0f
                var b = 0f
                for (k in sources.indices) {
                    val at = sources[k] * outW + x
                    r += rowR[at] * weights[k]
                    g += rowG[at] * weights[k]
                    b += rowB[at] * weights[k]
                }
                // Rounded to bytes, as an 8-bit resize leaves them.
                outR[o * outW + x] = Math.rint(r.toDouble()).toFloat() / BYTE
                outG[o * outW + x] = Math.rint(g.toDouble()).toFloat() / BYTE
                outB[o * outW + x] = Math.rint(b.toDouble()).toFloat() / BYTE
            }
        }
        return Triple(outR, outG, outB)
    }

    /** A plain area average of a single channel of [w] x [h] down to [outW] x [outH]. */
    private fun boxShrink(values: FloatArray, w: Int, h: Int, outW: Int, outH: Int): FloatArray {
        val across = taps(w, outW, w)
        val down = taps(h, outH, h)
        val rows = FloatArray(outW * h)
        for (y in 0 until h) {
            for (o in 0 until outW) {
                var sum = 0f
                val sources = across.sources[o]
                for (k in sources.indices) sum += values[y * w + sources[k]] * across.weights[o][k]
                rows[y * outW + o] = sum
            }
        }
        return FloatArray(outW * outH) { i ->
            val o = i / outW
            val x = i % outW
            var sum = 0f
            val sources = down.sources[o]
            for (k in sources.indices) sum += rows[sources[k] * outW + x] * down.weights[o][k]
            sum
        }
    }

    /** Which source pixels each output pixel covers and by how much; indices past [real] repeat its last pixel. */
    private class Taps(val sources: Array<IntArray>, val weights: Array<FloatArray>)

    private fun taps(span: Int, out: Int, real: Int): Taps {
        val scale = span.toDouble() / out
        val sources = arrayOfNulls<IntArray>(out)
        val weights = arrayOfNulls<FloatArray>(out)
        for (o in 0 until out) {
            val lo = o * scale
            val hi = (o + 1) * scale
            val first = floor(lo).toInt()
            val end = min(ceil(hi).toInt(), span)
            sources[o] = IntArray(end - first) { min(first + it, real - 1) }
            weights[o] = FloatArray(end - first) { k ->
                val i = first + k
                ((min(hi, i + 1.0) - max(lo, i.toDouble())) / scale).toFloat()
            }
        }
        @Suppress("UNCHECKED_CAST")
        return Taps(sources as Array<IntArray>, weights as Array<FloatArray>)
    }

    private fun box3(values: FloatArray, w: Int, h: Int): FloatArray = FloatArray(w * h) { i ->
        val x = i % w
        val y = i / w
        var sum = 0f
        for (dy in -1..1) for (dx in -1..1) sum += values[(y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)]
        sum / NINE
    }

    /** Linear between the closest ranks, as numpy's default quantile. */
    private fun quantile(values: FloatArray, q: Float): Float {
        val sorted = values.sortedArray()
        val at = q * (sorted.size - 1)
        val low = floor(at).toInt()
        val high = min(low + 1, sorted.size - 1)
        return sorted[low] + (sorted[high] - sorted[low]) * (at - low)
    }

    fun hash2(x: Double, y: Double): Double {
        val s = sin(x * HASH_X + y * HASH_Y) * HASH_SCALE
        return s - floor(s)
    }

    private fun luminance(r: Float, g: Float, b: Float) = LUM_R * r + LUM_G * g + LUM_B * b
    private fun byteOf(v: Float) = Math.rint(v.coerceIn(0f, 1f) * BYTE.toDouble()).toInt()
    private fun rgb(r: Int, g: Int, b: Int) = OPAQUE or (r shl RED) or (g shl GREEN) or b

    private const val OPAQUE = -0x1000000
    private const val RED = 16
    private const val GREEN = 8
    private const val BYTE_MASK = 0xFF
    private const val BYTE = 255f
    private const val SUBS = 4
    private const val NINE = 9f
    private const val HALF = 0.5f
    private const val HALF_TURN = 180f
    private const val EDGE_QUANTILE = 0.95f
    private const val TONE_LOW = 0.01f
    private const val TONE_HIGH = 0.99f
    private const val TONE_MIN_SPAN = 0.05f
    private const val EMPTY_TONE = 0.08f
    private const val LINE_TONE = 0.15f
    private const val LINE_A = 22.5f
    private const val LINE_B = 67.5f
    private const val LINE_C = 112.5f
    private const val LINE_D = 157.5f
    private const val SATURATION = 1.3f
    private const val GREY_FLOOR = 0.04f
    private const val GREY_SPAN = 0.16f
    private const val LIGHT_BASE = 0.4f
    private const val LIGHT_GAIN = 0.6f
    private const val MIN_DIVISOR = 0.001f
    private const val INSIDE_REACH = 0.35
    private const val OUTSIDE_START = 0.3
    private const val OUTSIDE_REACH = 0.7
    private const val ORDER_BASE = 0.82
    private const val ORDER_ROUGH = 0.18
    private const val ROUGH_X = 1.7
    private const val ROUGH_Y = 2.3
    private const val HASH_X = 127.1
    private const val HASH_Y = 311.7
    private const val HASH_SCALE = 43758.5453
    private const val LUM_R = 0.2126f
    private const val LUM_G = 0.7152f
    private const val LUM_B = 0.0722f
}
