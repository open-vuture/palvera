package com.openvuture.palvera.launcher.outline

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

// Ported from Velumeron's subject-map.py, after WallpaperFx by Diego Malagrida (pocket-dots, GPL-3.0).
/** Field and order maps for outline.frag; opaque ARGB, since a premultiplied upload breaks them. */
class TransitionMaps(
    val width: Int,
    val height: Int,
    val field: IntArray,
    val order: IntArray,
    val centerX: Float,
    val centerY: Float,
) {
    companion object {
        const val LONG_EDGE = 1280
        const val SD_RANGE = 16f
        private const val MIN_CONTOUR_LENGTH = 40
        private const val MIN_CONTOUR_AREA = 0.0008f
        private const val DEEP_PERCENTILE = 0.99f
        private const val ORDER_BLUR = 4f
        private const val BYTE = 255
        private const val WORD = 65535f

        /** The map's size for a picture of [width] x [height]: [LONG_EDGE] at most, aspect kept. */
        fun mapSize(width: Int, height: Int): Pair<Int, Int> {
            val scale = min(1f, LONG_EDGE.toFloat() / max(width, height))
            return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
        }

        /** Null when [matte] (0..1 per cell, already refined) holds no subject. */
        fun build(matte: FloatArray, width: Int, height: Int, seed: Long): TransitionMaps? {
            val n = width * height
            require(matte.size == n) { "matte must be $width x $height" }
            val subject = BooleanArray(n) { matte[it] > 0.5f }
            if (subject.none { it }) return null

            // Each distance transform lives only in its step: holding them all doubled the heap's peak.
            val signed = SignedDistance.of(matte, width, height)
            val inner = innerDepth(subject, width, height)
            val arrival = arrival(subject, width, height, seed)
            val line = lineOrder(subject, signed, width, height)

            val field = IntArray(n) { i -> opaque(line[i], (inner[i] * BYTE + 0.5f).toInt().coerceIn(0, BYTE), encodeSigned(signed[i])) }
            val order = IntArray(n) { i ->
                val q = (arrival[i] * WORD + 0.5f).toInt().coerceIn(0, WORD.toInt())
                opaque(0, q shr 8, q and BYTE)
            }
            var sx = 0.0; var sy = 0.0; var count = 0
            for (i in 0 until n) if (subject[i]) { sx += i % width + 0.5; sy += i / width + 0.5; count++ }
            return TransitionMaps(width, height, field, order, (sx / count / width).toFloat(), (sy / count / height).toFloat())
        }

        /** 0 on the outline to 1 at the deepest point (its 99th percentile, so one spike does not flatten the rest). */
        private fun innerDepth(subject: BooleanArray, width: Int, height: Int): FloatArray {
            val toRest = DistanceTransform.of(BooleanArray(subject.size) { !subject[it] }, width, height)
            val inside = FloatArray(subject.size) { if (subject[it]) toRest.distance(it) else 0f }
            val depths = FloatArray(subject.count { it })
            var k = 0
            for (i in subject.indices) if (subject[i]) depths[k++] = inside[i]
            depths.sort()
            val deep = max(depths[((depths.size - 1) * DEEP_PERCENTILE).toInt()], 1f)
            return FloatArray(subject.size) { (inside[it] / deep).coerceIn(0f, 1f) }
        }

        /** Outwards from the subject, roughened so the front is not a plain offset of its silhouette, ranked so area arrives at a steady rate. */
        private fun arrival(subject: BooleanArray, width: Int, height: Int, seed: Long): FloatArray {
            val toSubject = DistanceTransform.of(subject, width, height)
            val random = Random(seed)
            val coarse = Noise.value(random, width, height, width / 9f)
            val fine = Noise.value(random, width, height, width / 28f)
            val longest = max(width, height)
            val outside = IntArray(subject.count { !it })
            var k = 0
            for (i in subject.indices) if (!subject[i]) outside[k++] = i
            // Ranked by sorting (value bits, index) pairs: non-negative float bits sort like the floats.
            val keys = LongArray(outside.size) { k ->
                val i = outside[k]
                val noise = 0.6f * coarse[i] + 0.4f * fine[i]
                val warped = toSubject.distance(i) * (0.75f + 0.5f * noise) + noise * 0.08f * longest
                (warped.toRawBits().toLong() shl 32) or i.toLong()
            }
            keys.sort()
            val order = FloatArray(subject.size)
            val last = max(keys.size - 1, 1).toFloat()
            for (rank in keys.indices) order[(keys[rank] and 0xFFFFFFFFL).toInt()] = rank / last
            return Noise.blur(order, width, height, ORDER_BLUR)
        }

        /** R of the field. Tiny contours get no line, and none runs along the picture's border. */
        private fun lineOrder(subject: BooleanArray, signed: FloatArray, width: Int, height: Int): IntArray {
            val n = subject.size
            val contours = Contours.of(subject, width, height, MIN_CONTOUR_LENGTH, (MIN_CONTOUR_AREA * n).toInt())
            val edge = BooleanArray(n)
            val param = FloatArray(n)
            for (c in contours) {
                val len = c.size
                val step = FloatArray(len) { k ->
                    val a = c[k]; val b = c[(k + 1) % len]
                    hypot((a % width - b % width).toFloat(), (a / width - b / width).toFloat())
                }
                val s = FloatArray(len)
                for (k in 1 until len) s[k] = s[k - 1] + step[k - 1]
                val length = s[len - 1] + step[len - 1]
                var topK = 0
                for (k in 1 until len) if (c[k] / width < c[topK] / width) topK = k
                for (k in 0 until len) {
                    val along = ((s[k] - s[topK]) % length + length) % length
                    val x = c[k] % width; val y = c[k] / width
                    val onBorder = x <= 1 || x >= width - 2 || y <= 1 || y >= height - 2
                    edge[c[k]] = true
                    param[c[k]] = if (onBorder) -1f else min(along, length - along) / (length / 2)
                }
            }
            val line = IntArray(n)
            if (edge.none { it }) return line
            val nearest = DistanceTransform.of(edge, width, height).nearest
            for (i in 0 until n) {
                if (abs(signed[i]) >= SD_RANGE) continue
                val v = param[nearest[i]]
                line[i] = if (v < 0f) 0 else (v * BYTE).toInt().coerceIn(1, BYTE)
            }
            return line
        }

        private fun encodeSigned(sd: Float): Int = ((sd + SD_RANGE) / (2 * SD_RANGE) * BYTE + 0.5f).toInt().coerceIn(0, BYTE)

        private fun opaque(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
