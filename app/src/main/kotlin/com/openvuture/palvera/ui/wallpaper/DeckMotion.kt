package com.openvuture.palvera.ui.wallpaper

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** position is the fractional card index; every function suspends until done or cancelled. */
class DeckMotion(initial: Float, private val cardCount: () -> Int) {
    val position = Animatable(initial)

    private val last: Float get() = (cardCount() - 1).coerceAtLeast(0).toFloat()

    val nearest: Int get() = position.value.roundToInt().coerceIn(0, last.toInt())

    /** Follows a finger: [raw] is where the finger would put the deck without the detent. */
    suspend fun follow(raw: Float) {
        position.snapTo(DeckGeometry.ratchet(clamp(raw), weight = 1f))
    }

    /** One eased movement onto [target], longer for a longer way but never slow. */
    suspend fun glideTo(target: Int) {
        val to = target.coerceIn(0, last.toInt()).toFloat()
        val distance = abs(to - position.value)
        val duration = min(MAX_GLIDE_MS, BASE_GLIDE_MS + (distance * GLIDE_MS_PER_CARD).toInt())
        position.animateTo(to, tween(duration, easing = InOutCubic))
    }

    /** Velocity in cards per millisecond. */
    suspend fun spin(from: Float, velocity: Float) {
        var raw = from
        var speed = velocity
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val elapsedMs = min(MAX_FRAME_MS, (now - lastNanos) / NANOS_PER_MS)
            lastNanos = now
            speed *= FRICTION.pow(elapsedMs)
            raw = clamp(raw + speed * elapsedMs)
            if (raw <= -EDGE_GIVE || raw >= last + EDGE_GIVE) speed = 0f
            val weight = max(0f, 1f - abs(speed) / FULL_SPEED)
            position.snapTo(DeckGeometry.ratchet(raw, weight))
            if (abs(speed) < SETTLE_SPEED) break
        }
        glideTo(position.value.roundToInt())
    }

    /** A little give past the first and the last card, so the ends feel like ends, not walls. */
    fun clamp(raw: Float): Float = raw.coerceIn(-EDGE_GIVE, last + EDGE_GIVE)

    private companion object {
        val InOutCubic = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
        const val BASE_GLIDE_MS = 200
        const val GLIDE_MS_PER_CARD = 70
        const val MAX_GLIDE_MS = 560

        /** Speed kept per millisecond of a spin. */
        const val FRICTION = 0.995f

        /** Cards per millisecond: above it the ratchet is off, below it fades in. */
        const val FULL_SPEED = 0.004f

        /** Cards per millisecond under which a spin ends and settles. */
        const val SETTLE_SPEED = 0.0011f
        const val EDGE_GIVE = 0.45f
        const val MAX_FRAME_MS = 32f
        const val NANOS_PER_MS = 1_000_000f
    }
}

/** Cards per millisecond above which a release flings the deck instead of settling it. */
const val FLING_SPEED = 0.0015f
