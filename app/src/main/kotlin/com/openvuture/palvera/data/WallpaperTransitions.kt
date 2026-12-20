package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R
import kotlin.random.Random

enum class TransitionKind(@StringRes val labelRes: Int, val needsOutline: Boolean) {
    Normal(R.string.wallpaper_transition_kind_normal, needsOutline = false),
    Depth(R.string.wallpaper_transition_kind_depth, needsOutline = true),
    Special(R.string.wallpaper_transition_kind_special, needsOutline = true),
    Ascii(R.string.wallpaper_transition_kind_ascii, needsOutline = false),
}

enum class TransitionGroup(@StringRes val labelRes: Int) {
    Subject(R.string.wallpaper_outline_the_subject),
    Background(R.string.wallpaper_outline_the_background),
}

/** Stored by name, never renamed; [shaderIndex] is change.frag's or ascii.frag's `mode`, or outline.frag's `style`/`reveal`. */
enum class TransitionEffect(
    val kind: TransitionKind,
    @StringRes val labelRes: Int,
    val shaderIndex: Int,
    val group: TransitionGroup? = null,
) {
    Fade(TransitionKind.Normal, R.string.wallpaper_transition_fade, 0),
    Slide(TransitionKind.Normal, R.string.wallpaper_transition_slide, 1),
    Push(TransitionKind.Normal, R.string.wallpaper_transition_push, 2),
    Zoom(TransitionKind.Normal, R.string.wallpaper_transition_zoom, 3),
    Wipe(TransitionKind.Normal, R.string.wallpaper_transition_wipe, 6),
    Flicker(TransitionKind.Normal, R.string.wallpaper_transition_flicker, 7),
    Grow(TransitionKind.Normal, R.string.wallpaper_transition_grow, 4),
    Outer(TransitionKind.Normal, R.string.wallpaper_transition_outer, 5),
    Load(TransitionKind.Normal, R.string.wallpaper_transition_load, 8),
    Cut(TransitionKind.Normal, R.string.wallpaper_transition_cut, -1),
    Pen(TransitionKind.Depth, R.string.wallpaper_outline_style_pen, 0, TransitionGroup.Subject),
    Cutout(TransitionKind.Depth, R.string.wallpaper_outline_style_cutout, 1, TransitionGroup.Subject),
    Ink(TransitionKind.Depth, R.string.wallpaper_outline_style_ink, 2, TransitionGroup.Subject),
    Silhouette(TransitionKind.Depth, R.string.wallpaper_outline_style_silhouette, 3, TransitionGroup.Subject),
    Outward(TransitionKind.Depth, R.string.wallpaper_outline_reveal_outward, 0, TransitionGroup.Background),
    Radial(TransitionKind.Depth, R.string.wallpaper_outline_reveal_clock_hand, 1, TransitionGroup.Background),
    Iris(TransitionKind.Depth, R.string.wallpaper_outline_reveal_iris, 2, TransitionGroup.Background),
    Sweep(TransitionKind.Depth, R.string.wallpaper_outline_reveal_sweep, 3, TransitionGroup.Background),
    Dissolve(TransitionKind.Depth, R.string.wallpaper_outline_reveal_dissolve, 4, TransitionGroup.Background),
    Sponge(TransitionKind.Special, R.string.wallpaper_transition_sponge, 4),
    Contours(TransitionKind.Special, R.string.wallpaper_transition_contours, 5),
    Dust(TransitionKind.Special, R.string.wallpaper_transition_dust, 6),
    Tear(TransitionKind.Special, R.string.wallpaper_transition_tear, 7),
    Recompute(TransitionKind.Ascii, R.string.wallpaper_transition_recompute, 0),
    Decode(TransitionKind.Ascii, R.string.wallpaper_transition_decode, 1),
    Type(TransitionKind.Ascii, R.string.wallpaper_transition_type, 2),
    Flap(TransitionKind.Ascii, R.string.wallpaper_transition_flap, 3),
    Ripple(TransitionKind.Ascii, R.string.wallpaper_transition_ripple, 4),
    Crumble(TransitionKind.Ascii, R.string.wallpaper_transition_crumble, 5),
    ;

    companion object {
        /** Off out of the box: a cut is no change to watch. */
        val DEFAULT_OFF: Set<TransitionEffect> = setOf(Cut)

        fun of(kind: TransitionKind, group: TransitionGroup? = null): List<TransitionEffect> =
            entries.filter { it.kind == kind && (group == null || it.group == group) }
    }
}

enum class TransitionSpeed(@StringRes val labelRes: Int, val factor: Float) {
    Slow(R.string.wallpaper_transition_speed_slow, 1.6f),
    Normal(R.string.wallpaper_transition_speed_normal, 1f),
    Fast(R.string.wallpaper_transition_speed_fast, 0.6f),
}

sealed interface TransitionRoll {
    data class Plain(val effect: TransitionEffect) : TransitionRoll
    data class Depth(val style: Int, val reveal: Int) : TransitionRoll
    data class Ascii(val effect: TransitionEffect) : TransitionRoll
}

/** Keeps what is off, so an effect added later starts on. */
data class TransitionChoice(
    val effectsOff: Set<TransitionEffect> = TransitionEffect.DEFAULT_OFF,
    val speed: TransitionSpeed = TransitionSpeed.Normal,
) {
    fun isOn(effect: TransitionEffect): Boolean = effect !in effectsOff

    fun with(effect: TransitionEffect, on: Boolean): TransitionChoice =
        copy(effectsOff = if (on) effectsOff - effect else effectsOff + effect)

    private fun onIn(kind: TransitionKind, group: TransitionGroup? = null) = TransitionEffect.of(kind, group).filter(::isOn)

    /** Something must be on in every group it rolls from: a depth change needs a style and a background. */
    fun runnable(kind: TransitionKind): Boolean =
        TransitionEffect.of(kind).map { it.group }.distinct().all { onIn(kind, it).isNotEmpty() }

    /** Nothing runnable: a fade stands in for an outline still without maps, otherwise a cut. */
    fun roll(plainReady: Boolean, subjectReady: Boolean, asciiReady: Boolean, random: Random = Random.Default): TransitionRoll {
        val pool = TransitionKind.entries.filter { kind ->
            runnable(kind) && when {
                kind == TransitionKind.Ascii -> asciiReady
                kind.needsOutline -> subjectReady
                else -> plainReady
            }
        }
        if (pool.isEmpty()) {
            val waitingForMaps = TransitionKind.entries.any { it.needsOutline && runnable(it) }
            return TransitionRoll.Plain(if (plainReady && waitingForMaps) TransitionEffect.Fade else TransitionEffect.Cut)
        }
        return when (val kind = pool[random.nextInt(pool.size)]) {
            TransitionKind.Normal -> TransitionRoll.Plain(onIn(kind).random(random))
            TransitionKind.Depth -> TransitionRoll.Depth(
                style = onIn(kind, TransitionGroup.Subject).random(random).shaderIndex,
                reveal = onIn(kind, TransitionGroup.Background).random(random).shaderIndex,
            )
            TransitionKind.Special -> TransitionRoll.Depth(style = onIn(kind).random(random).shaderIndex, reveal = 0)
            TransitionKind.Ascii -> TransitionRoll.Ascii(onIn(kind).random(random))
        }
    }
}
