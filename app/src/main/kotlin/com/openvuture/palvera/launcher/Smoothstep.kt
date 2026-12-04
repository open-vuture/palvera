package com.openvuture.palvera.launcher

internal fun smoothstep(value: Float, low: Float, high: Float): Float {
    val t = ((value - low) / (high - low)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
