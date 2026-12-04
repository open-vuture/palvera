package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R

// No kotlin.random.Random import: the constant Random below would shadow it.

/** The outline shader's `style` (assets/shaders/outline.frag); [Random] rolls one per change. */
enum class OutlineStyle(@StringRes val labelRes: Int, private val shaderIndex: Int?) {
    Random(R.string.wallpaper_outline_style_random, null),
    Pen(R.string.wallpaper_outline_style_pen, 0),
    Cutout(R.string.wallpaper_outline_style_cutout, 1),
    Ink(R.string.wallpaper_outline_style_ink, 2),
    Silhouette(R.string.wallpaper_outline_style_silhouette, 3),
    ;

    fun roll(random: kotlin.random.Random): Int = shaderIndex ?: random.nextInt(entries.size - 1)
}

/** How the rest of the picture follows the subject: the shader's `reveal`. */
enum class OutlineReveal(@StringRes val labelRes: Int, private val shaderIndex: Int?) {
    Random(R.string.wallpaper_outline_reveal_random, null),
    Outward(R.string.wallpaper_outline_reveal_outward, 0),
    Radial(R.string.wallpaper_outline_reveal_clock_hand, 1),
    Iris(R.string.wallpaper_outline_reveal_iris, 2),
    Sweep(R.string.wallpaper_outline_reveal_sweep, 3),
    Dissolve(R.string.wallpaper_outline_reveal_dissolve, 4),
    ;

    fun roll(random: kotlin.random.Random): Int = shaderIndex ?: random.nextInt(entries.size - 1)
}
