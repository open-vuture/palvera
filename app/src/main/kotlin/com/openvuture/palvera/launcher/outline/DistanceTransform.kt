package com.openvuture.palvera.launcher.outline

import kotlin.math.sqrt

/** Felzenszwalb-Huttenlocher EDT; doubles, because FAR plus a square loses everything in a float. */
object DistanceTransform {

    /** What a cell gets when the grid has no seed at all. */
    const val FAR = 1e20

    class Result(val squared: DoubleArray, val nearest: IntArray) {
        fun distance(index: Int): Float = sqrt(squared[index]).toFloat()
    }

    fun of(seed: BooleanArray, width: Int, height: Int): Result {
        require(seed.size == width * height) { "seed must be $width x $height, got ${seed.size}" }
        val n = maxOf(width, height)
        val f = DoubleArray(n)
        val d = DoubleArray(n)
        val arg = IntArray(n)
        val v = IntArray(n)
        val z = DoubleArray(n + 1)

        val columnSquared = DoubleArray(seed.size)
        val columnNearestY = IntArray(seed.size)
        for (x in 0 until width) {
            for (y in 0 until height) f[y] = if (seed[y * width + x]) 0.0 else FAR
            envelope(f, height, d, arg, v, z)
            for (y in 0 until height) {
                columnSquared[y * width + x] = d[y]
                columnNearestY[y * width + x] = arg[y]
            }
        }

        val squared = DoubleArray(seed.size)
        val nearest = IntArray(seed.size)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) f[x] = columnSquared[row + x]
            envelope(f, width, d, arg, v, z)
            for (x in 0 until width) {
                squared[row + x] = d[x]
                nearest[row + x] = columnNearestY[row + arg[x]] * width + arg[x]
            }
        }
        return Result(squared, nearest)
    }

    private fun envelope(f: DoubleArray, n: Int, d: DoubleArray, arg: IntArray, v: IntArray, z: DoubleArray) {
        var k = 0
        v[0] = 0
        z[0] = Double.NEGATIVE_INFINITY
        z[1] = Double.POSITIVE_INFINITY
        for (q in 1 until n) {
            var s = intersection(f, q, v[k])
            while (s <= z[k]) {
                k--
                s = intersection(f, q, v[k])
            }
            k++
            v[k] = q
            z[k] = s
            z[k + 1] = Double.POSITIVE_INFINITY
        }
        k = 0
        for (q in 0 until n) {
            while (z[k + 1] < q) k++
            val dq = (q - v[k]).toDouble()
            d[q] = dq * dq + f[v[k]]
            arg[q] = v[k]
        }
    }

    private fun intersection(f: DoubleArray, q: Int, p: Int): Double =
        ((f[q] + q.toDouble() * q) - (f[p] + p.toDouble() * p)) / (2.0 * q - 2.0 * p)
}
