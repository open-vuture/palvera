package com.openvuture.palvera.launcher.live

import android.view.Surface

internal object DisplayUpright {

    private const val QUARTER = 90f

    /** Clockwise upright angle, or null upside down; [hint] decides while the rotation is stale. */
    fun of(width: Int, height: Int, rotation: Int?, hint: Float): Float? {
        if (height >= width) return if (rotation == Surface.ROTATION_180) null else 0f
        // The display turns against the hand: a phone turned clockwise shows ROTATION_270.
        return when (rotation) {
            Surface.ROTATION_270 -> QUARTER
            Surface.ROTATION_90 -> -QUARTER
            else -> if (hint < 0f) -QUARTER else QUARTER
        }
    }

    fun isNaturallyPortrait(width: Int, height: Int, rotation: Int?): Boolean {
        val sideways = when (rotation) {
            Surface.ROTATION_0, Surface.ROTATION_180 -> false
            Surface.ROTATION_90, Surface.ROTATION_270 -> true
            else -> return false
        }
        return (height > width) != sideways
    }
}
