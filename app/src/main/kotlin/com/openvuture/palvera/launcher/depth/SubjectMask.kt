package com.openvuture.palvera.launcher.depth

import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.launcher.smoothstep
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Model cells stretch per axis over the picture, which undoes the model's square squash. */
class SubjectMask(val columns: Int, val rows: Int, private val values: FloatArray) {

    constructor(size: Int, values: FloatArray) : this(size, size, values)

    init {
        require(columns > 1 && rows > 1 && values.size == columns * rows) { "mask must be $columns x $rows, got ${values.size}" }
    }

    val coverage: Float get() = values.count { it >= MIDPOINT }.toFloat() / values.size

    /** Near-zero coverage is noise; near-full means no single subject was found. */
    val hasSubject: Boolean get() = coverage in MIN_COVERAGE..MAX_COVERAGE && core >= MIN_CORE

    /** Share of sure cells; a picture without a clear subject has no sure core. */
    val core: Float get() = values.count { it >= SURE }.toFloat() / values.size

    /** Unsure cells attached to a sure core count as opaque subject, with holes filled. */
    private val alphaGrid: FloatArray by lazy {
        val attached = attachedToCore()
        FloatArray(values.size) { i ->
            when {
                !attached[i] -> feather(values[i])
                values[i] < ATTACHED_LOW -> 1f // a filled hole
                else -> smoothstep(values[i], ATTACHED_LOW, ATTACHED_HIGH)
            }
        }
    }

    /** Cells at least [ATTACHED_LOW] that reach a sure cell through such cells, and their holes. */
    private fun attachedToCore(): BooleanArray {
        val attached = BooleanArray(values.size)
        val stack = IntArray(values.size)
        var top = 0
        for (i in values.indices) if (values[i] >= SURE) {
            attached[i] = true
            stack[top++] = i
        }
        while (top > 0) {
            val at = stack[--top]
            forNeighbours(at) { next ->
                if (values[next] >= ATTACHED_LOW && !attached[next]) {
                    attached[next] = true
                    stack[top++] = next
                }
            }
        }
        // A hole is what the edge of the picture cannot reach without crossing the attached cells.
        val outside = BooleanArray(values.size)
        for (i in values.indices) {
            val x = i % columns
            val y = i / columns
            if ((x == 0 || y == 0 || x == columns - 1 || y == rows - 1) && !attached[i]) {
                outside[i] = true
                stack[top++] = i
            }
        }
        while (top > 0) {
            val at = stack[--top]
            forNeighbours(at) { next ->
                if (!attached[next] && !outside[next]) {
                    outside[next] = true
                    stack[top++] = next
                }
            }
        }
        return BooleanArray(values.size) { attached[it] || !outside[it] }
    }

    private inline fun forNeighbours(at: Int, visit: (Int) -> Unit) {
        val x = at % columns
        val y = at / columns
        for (dy in -1..1) for (dx in -1..1) {
            val nx = x + dx
            val ny = y + dy
            if ((dx != 0 || dy != 0) && nx in 0 until columns && ny in 0 until rows) visit(ny * columns + nx)
        }
    }

    /** The probability at pixel ([x], [y]) of a [width] x [height] picture, sampled bilinearly. */
    fun valueAt(x: Int, y: Int, width: Int, height: Int): Float = sample((x + HALF) / width, (y + HALF) / height)

    /** The probability at ([u], [v]), each 0..1 across the whole picture, sampled bilinearly. */
    fun sample(u: Float, v: Float): Float =
        GlowReach.bilinear(values, columns, rows, u * columns - HALF, v * rows - HALF)

    /** The cutout's opacity at ([u], [v]), 0..1, sampled from the per-cell opacity. */
    fun opacity(u: Float, v: Float): Float =
        GlowReach.bilinear(alphaGrid, columns, rows, u * columns - HALF, v * rows - HALF)

    /** The cutout's alpha at a pixel, 0 to 255; pixel centres map onto cell centres, so it does not drift. */
    fun alphaAt(x: Int, y: Int, width: Int, height: Int): Int =
        (opacity((x + HALF) / width, (y + HALF) / height) * OPAQUE).roundToInt()

    /** Bounds of cells at least half opaque, inclusive, or null when there are none. */
    fun opaqueCellBounds(): IntArray? {
        var left = columns; var top = rows; var right = -1; var bottom = -1
        for (i in alphaGrid.indices) if (alphaGrid[i] >= MIDPOINT) {
            val x = i % columns; val y = i / columns
            left = min(left, x); right = max(right, x); top = min(top, y); bottom = max(bottom, y)
        }
        return if (right < 0) null else intArrayOf(left, top, right, bottom)
    }

    /** One deflated byte per cell: fine enough for the edge, and a mostly-zero mask stays small. */
    fun encode(): ByteArray {
        val cells = ByteArray(values.size) { (values[it].coerceIn(0f, 1f) * OPAQUE).roundToInt().toByte() }
        val deflater = Deflater(Deflater.BEST_SPEED)
        val packed = try {
            deflater.setInput(cells)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val chunk = ByteArray(DEFLATE_CHUNK)
            while (!deflater.finished()) out.write(chunk, 0, deflater.deflate(chunk))
            out.toByteArray()
        } finally {
            deflater.end()
        }
        return ByteBuffer.allocate(HEADER_BYTES + packed.size)
            .putInt(MAGIC).putInt(columns).putInt(rows).put(packed).array()
    }

    companion object {
        const val MIDPOINT = 0.5f

        /** A smooth step, not a hard threshold, or the stretched 320-cell mask leaves a jagged rim. */
        const val FEATHER_LOW = 0.35f
        const val FEATHER_HIGH = 0.65f

        const val MIN_COVERAGE = 0.005f
        const val MAX_COVERAGE = 0.9f

        const val SURE = 0.8f

        /** A sure core under 0.4% of the picture is a speck, not a subject in front of anything. */
        const val MIN_CORE = 0.004f

        /** 0.08 dragged in the model's halo; the unsure parts it is for sit at 0.2 and up. */
        const val ATTACHED_LOW = 0.14f
        const val ATTACHED_HIGH = 0.2f

        private const val OPAQUE = 255
        private const val HALF = 0.5f
        private const val MAGIC = 0x504D534B // "PMSK"
        private const val HEADER_BYTES = 12
        private const val DEFLATE_CHUNK = 16384


        /** Reads what [encode] wrote; null when the bytes are not a mask in that format. */
        fun decode(bytes: ByteArray): SubjectMask? {
            if (bytes.size < HEADER_BYTES) return null
            val header = ByteBuffer.wrap(bytes)
            if (header.int != MAGIC) return null
            val columns = header.int
            val rows = header.int
            if (columns !in 2..SubjectCrop.MAX_GRID || rows !in 2..SubjectCrop.MAX_GRID) return null
            val cells = ByteArray(columns * rows)
            val inflater = Inflater()
            try {
                inflater.setInput(bytes, HEADER_BYTES, bytes.size - HEADER_BYTES)
                if (inflater.inflate(cells) != cells.size || !inflater.finished()) return null
            } catch (e: DataFormatException) {
                return null
            } finally {
                inflater.end()
            }
            return SubjectMask(columns, rows, FloatArray(cells.size) { (cells[it].toInt() and BYTE) / OPAQUE.toFloat() })
        }

        fun feather(value: Float): Float = smoothstep(value, FEATHER_LOW, FEATHER_HIGH)
    }
}

/** U²-Net was trained on max-channel scaling plus ImageNet normalisation; plain 0..1 masks weaker. */
fun modelInput(pixels: IntArray): FloatArray {
    val brightest = pixels.maxOfOrNull { maxOf(it shr RED and BYTE, it shr GREEN and BYTE, it and BYTE) }
        ?.coerceAtLeast(1) ?: 1
    val out = FloatArray(pixels.size * CHANNELS)
    for (i in pixels.indices) {
        val pixel = pixels[i]
        out[i * CHANNELS] = ((pixel shr RED and BYTE).toFloat() / brightest - MEAN[0]) / STD[0]
        out[i * CHANNELS + 1] = ((pixel shr GREEN and BYTE).toFloat() / brightest - MEAN[1]) / STD[1]
        out[i * CHANNELS + 2] = ((pixel and BYTE).toFloat() / brightest - MEAN[2]) / STD[2]
    }
    return out
}

/** Picture, fit and size all change the cutout; the model version keeps old answers out. */
fun depthKey(entry: WallpaperEntry, width: Int, height: Int): String =
    listOf(
        entry.id,
        entry.fit.name,
        (entry.zoom * PERCENT).roundToInt(),
        (entry.offsetX * PERCENT).roundToInt(),
        (entry.offsetY * PERCENT).roundToInt(),
        "${width}x$height",
        "m$MODEL_VERSION",
    ).joinToString("_")

/** The picture id a [depthKey] was made for: the key is the id and six fixed fields after it. */
fun depthKeyEntryId(key: String): String = key.split("_").dropLast(DEPTH_KEY_FIELDS_AFTER_ID).joinToString("_")

private const val DEPTH_KEY_FIELDS_AFTER_ID = 6

/** Bumped whenever the bundled model or the mask arithmetic changes. */
const val MODEL_VERSION = 5

private const val CHANNELS = 3
private const val RED = 16
private const val GREEN = 8
private const val BYTE = 0xFF
private const val PERCENT = 100f
private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)
