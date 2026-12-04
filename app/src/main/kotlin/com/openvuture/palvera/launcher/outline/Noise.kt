package com.openvuture.palvera.launcher.outline

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.random.Random

// Ported from Velumeron's assets/scripts/subject-map.py (`value_noise`), after WallpaperFx by
// Diego Malagrida (pocket-dots, GPL-3.0).
/** Value noise and a scipy-style gaussian_filter blur with clamped edges. */
object Noise {

    /** Smooth noise in 0..1 with a lattice point every [scale] cells, smoothstep-interpolated. */
    fun value(random: Random, width: Int, height: Int, scale: Float): FloatArray {
        val nx = (width / scale).toInt() + 3
        val ny = (height / scale).toInt() + 3
        val lattice = FloatArray(nx * ny) { random.nextFloat() }
        val out = FloatArray(width * height)
        for (y in 0 until height) {
            val gy = y / scale
            val iy = gy.toInt()
            val fy = smooth(gy - iy)
            for (x in 0 until width) {
                val gx = x / scale
                val ix = gx.toInt()
                val fx = smooth(gx - ix)
                val top = lattice[iy * nx + ix] * (1 - fx) + lattice[iy * nx + ix + 1] * fx
                val bottom = lattice[(iy + 1) * nx + ix] * (1 - fx) + lattice[(iy + 1) * nx + ix + 1] * fx
                out[y * width + x] = top * (1 - fy) + bottom * fy
            }
        }
        return out
    }

    /** Separable Gaussian blur, edges clamped, cut at four sigma as scipy does. */
    fun blur(values: FloatArray, width: Int, height: Int, sigma: Float): FloatArray {
        if (sigma <= 0f) return values.copyOf()
        val radius = ceil(TRUNCATE * sigma).toInt()
        val kernel = FloatArray(2 * radius + 1) { i ->
            val t = (i - radius) / sigma
            exp(-0.5f * t * t)
        }
        val total = kernel.sum()
        for (i in kernel.indices) kernel[i] /= total
        val pass = FloatArray(values.size)
        for (y in 0 until height) for (x in 0 until width) {
            var acc = 0f
            for (k in -radius..radius) acc += kernel[k + radius] * values[y * width + (x + k).coerceIn(0, width - 1)]
            pass[y * width + x] = acc
        }
        val out = FloatArray(values.size)
        for (y in 0 until height) for (x in 0 until width) {
            var acc = 0f
            for (k in -radius..radius) acc += kernel[k + radius] * pass[(y + k).coerceIn(0, height - 1) * width + x]
            out[y * width + x] = acc
        }
        return out
    }

    private fun smooth(t: Float) = t * t * (3 - 2 * t)

    private const val TRUNCATE = 4f
}
