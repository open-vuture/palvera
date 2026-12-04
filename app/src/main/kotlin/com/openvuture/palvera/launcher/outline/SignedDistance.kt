package com.openvuture.palvera.launcher.outline

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sign

// Ported from Velumeron's subject-map.py, after WallpaperFx by Diego Malagrida (pocket-dots, GPL-3.0).
/** Signed distance to the soft matte's edge in cells, > 0 outside; sub-cell on the ramp, so smooth. */
object SignedDistance {

    fun of(matte: FloatArray, width: Int, height: Int): FloatArray {
        val subject = BooleanArray(matte.size) { matte[it] > HALF }
        val toSubject = DistanceTransform.of(subject, width, height)
        val toRest = DistanceTransform.of(BooleanArray(matte.size) { !subject[it] }, width, height)
        val sd = FloatArray(matte.size) { i ->
            val d = if (subject[i]) -toRest.distance(i) else toSubject.distance(i)
            d - HALF * sign(d) // the edge lies between cell centres
        }
        for (i in sd.indices) {
            val x = i % width
            val y = i / width
            val g = hypot(gradient(matte, x, y, width, height, alongX = true), gradient(matte, x, y, width, height, alongX = false))
            val m = matte[i]
            if (m > RAMP_LOW && m < RAMP_HIGH && g > MIN_SLOPE && abs(sd[i]) <= RAMP_REACH) {
                sd[i] = ((HALF - m) / max(g, MIN_DIVISOR)).coerceIn(-RAMP_REACH, RAMP_REACH)
            }
        }
        return Noise.blur(sd, width, height, SMOOTHING)
    }

    /** Central difference, one-sided at the border (numpy's `gradient`). */
    @Suppress("LongParameterList")
    private fun gradient(m: FloatArray, x: Int, y: Int, width: Int, height: Int, alongX: Boolean): Float {
        val (at, extent) = if (alongX) x to width else y to height
        if (extent < 2) return 0f
        fun value(p: Int) = if (alongX) m[y * width + p] else m[p * width + x]
        return when (at) {
            0 -> value(1) - value(0)
            extent - 1 -> value(extent - 1) - value(extent - 2)
            else -> (value(at + 1) - value(at - 1)) / 2f
        }
    }

    private const val HALF = 0.5f
    private const val RAMP_LOW = 0.02f
    private const val RAMP_HIGH = 0.98f
    private const val MIN_SLOPE = 0.02f
    private const val RAMP_REACH = 1.5f
    private const val MIN_DIVISOR = 1e-3f
    private const val SMOOTHING = 0.6f
}
