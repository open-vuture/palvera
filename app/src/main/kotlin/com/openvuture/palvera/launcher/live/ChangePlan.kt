package com.openvuture.palvera.launcher.live

import com.openvuture.palvera.data.TransitionEffect
import com.openvuture.palvera.data.TransitionSpeed
import kotlin.random.Random

/** Lengths and curves after Velumeron's WallSlot.qml and VtlConfig.qml. */
internal enum class ChangeEasing {
    Linear,

    /** A bubble: slow, then off. */
    InCubic,
    InOutQuad,
    ;

    fun apply(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return when (this) {
            Linear -> t
            InCubic -> t * t * t
            InOutQuad -> if (t < HALF) 2f * t * t else 1f - (2f - 2f * t).let { it * it } / 2f
        }
    }

    private companion object {
        const val HALF = 0.5f
    }
}

/** Everything one plain change draws with; [mode] is change.frag's. */
internal data class PlainChangePlan(
    val mode: Int,
    val width: Int,
    val height: Int,
    val slideX: Float,
    val slideY: Float,
    val wipeSide: Int,
    val centerX: Float,
    val centerY: Float,
    val ink: FloatArray,
    val durationMs: Float,
    val easing: ChangeEasing,
)

internal object ChangeTiming {
    const val PLAIN_MS = 700f
    const val LOAD_MS = 2_600f
    const val DEPTH_MS = 3_000f

    fun depthMs(speed: TransitionSpeed): Float = DEPTH_MS * speed.factor

    fun plainMs(effect: TransitionEffect, speed: TransitionSpeed): Float =
        (if (effect == TransitionEffect.Load) LOAD_MS else PLAIN_MS) * speed.factor

    /** ascii.frag times each mode in ms of these lengths. */
    fun asciiMs(effect: TransitionEffect, speed: TransitionSpeed): Float = when (effect) {
        TransitionEffect.Recompute -> RECOMPUTE_MS
        TransitionEffect.Decode -> DECODE_MS
        else -> ASCII_ROUNDS_MS
    } * speed.factor

    private const val RECOMPUTE_MS = 4_500f
    private const val DECODE_MS = 5_700f
    private const val ASCII_ROUNDS_MS = 5_750f
}

/** Left, right, up, down: the side the new picture comes from, and the wipe's side by the same roll. */
private val SIDES = listOf(-1f to 0f, 1f to 0f, 0f to -1f, 0f to 1f)

/** [effect] is never [TransitionEffect.Cut]: a cut is no change to plan. */
@Suppress("LongParameterList")
internal fun plainChangePlan(
    effect: TransitionEffect,
    speed: TransitionSpeed,
    width: Int,
    height: Int,
    ink: FloatArray,
    random: Random = Random.Default,
): PlainChangePlan {
    require(effect.shaderIndex >= 0) { "$effect has no change shader mode" }
    val side = random.nextInt(SIDES.size)
    // Off the outer fifth, so a circle opening at the very edge does not read as a wipe; load anywhere but the outer 5 %.
    val margin = if (effect == TransitionEffect.Load) LOAD_MARGIN else CIRCLE_MARGIN
    fun centred() = margin + random.nextFloat() * (1f - 2f * margin)
    return PlainChangePlan(
        mode = effect.shaderIndex,
        width = width,
        height = height,
        slideX = SIDES[side].first,
        slideY = SIDES[side].second,
        wipeSide = side,
        centerX = centred(),
        centerY = centred(),
        ink = ink,
        durationMs = ChangeTiming.plainMs(effect, speed),
        easing = when (effect) {
            TransitionEffect.Wipe, TransitionEffect.Flicker, TransitionEffect.Load -> ChangeEasing.Linear
            TransitionEffect.Grow, TransitionEffect.Outer -> ChangeEasing.InCubic
            else -> ChangeEasing.InOutQuad
        },
    )
}

private const val CIRCLE_MARGIN = 0.2f
private const val LOAD_MARGIN = 0.05f
