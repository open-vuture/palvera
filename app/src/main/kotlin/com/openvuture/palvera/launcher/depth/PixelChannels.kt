package com.openvuture.palvera.launcher.depth

/** Where each channel sits in an ARGB int, and how a channel byte becomes 0..1. */
internal const val RED_SHIFT = 16
internal const val GREEN_SHIFT = 8
internal const val BYTE_MASK = 0xFF
internal const val BYTE_MAX = 255f
internal const val RGB_CHANNELS = 3

/** ARGB pixels as interleaved RGB in 0..1, the guide every guided filter here reads. */
internal fun rgbGuide(pixels: IntArray): FloatArray {
    val guide = FloatArray(pixels.size * RGB_CHANNELS)
    for (i in pixels.indices) {
        guide[i * RGB_CHANNELS] = (pixels[i] shr RED_SHIFT and BYTE_MASK) / BYTE_MAX
        guide[i * RGB_CHANNELS + 1] = (pixels[i] shr GREEN_SHIFT and BYTE_MASK) / BYTE_MAX
        guide[i * RGB_CHANNELS + 2] = (pixels[i] and BYTE_MASK) / BYTE_MAX
    }
    return guide
}
