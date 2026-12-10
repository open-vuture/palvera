package com.openvuture.palvera.launcher.live

import com.openvuture.palvera.launcher.smoothstep
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

/** Turn transition arithmetic; degrees clockwise as the user sees it, 0 is upright portrait. */
internal object TiltAngle {

    /** The turn is complete this many degrees short of a side or of upright: a hand rarely gets all the way. */
    private const val ARRIVE_SHORT = 8f

    /** Release gap below the engage angle, so the turn does not flicker at the line. */
    private const val RELEASE_GAP = 15f

    /** Below this in-plane gravity (of 9.81) the phone is too flat for roll to mean anything. */
    private const val MIN_GRAVITY = 6f

    /** Where the landscape picture starts and ends its fade, as a share of a quarter turn. */
    private const val FADE_START = 0.3f
    private const val FADE_END = 0.7f

    private const val QUARTER = 90f

    /** Further than this from where the display stands, the phone is over upside down: no side to switch to. */
    private const val UPSIDE_DOWN_LEAN = 120f

    /** Must end before the Pixel switches sides (77-88 deg), or the screen sits empty meanwhile. */
    private const val SHEET_FADE_START = 40f
    private const val SHEET_FADE_END = 74f

    /** The painting's swap runs from halfway through the fade out to halfway through the fade in. */
    private const val SWAP_START = 0.25f
    private const val SWAP_END = 0.75f

    /** Past Android's own switch (~67 deg), or a short turn stays on a display that never follows. */
    private const val COMMIT_DEGREES = 70f

    /** Share of the engage angle from which the sensor reads at game rate. */
    private const val WAKE_SHARE = 0.5f
    private const val SLEEP_SHARE = 0.35f

    /** The spring's rate per second: settled to a few percent in about a quarter of a second. */
    private const val SPRING_RATE = 16f
    private const val MAX_STEP_SECONDS = 0.008f

    /** The longest glide into the side, so a stalled picture does not crawl there. */
    private const val MAX_GLIDE_SECONDS = 0.45f

    /** Upright gravity reads +y; turned clockwise x reads negative; null when flat. */
    fun roll(gravityX: Float, gravityY: Float): Float? {
        if (hypot(gravityX, gravityY) < MIN_GRAVITY) return null
        return Math.toDegrees(atan2(-gravityX, gravityY).toDouble()).toFloat()
    }

    /** From a side only towards upright: over upside down the picture would spin against the hand. */
    fun engages(roll: Float, rest: Float, engageDegrees: Float): Boolean {
        // Past a side the phone heads over upside down, never towards upright.
        if (rest != 0f && abs(roll) > QUARTER) return false
        return lean(roll, rest) >= engageDegrees
    }

    fun releases(roll: Float, rest: Float, engageDegrees: Float): Boolean =
        lean(roll, rest) < engageDegrees - RELEASE_GAP

    /** A side Android declined stays declined until the display goes there or the hand comes back. */
    fun stillDeclined(declined: Float?, roll: Float, displayUpright: Float?, engageDegrees: Float): Float? = when {
        declined == null || displayUpright == null -> declined
        displayUpright == declined || releases(roll, displayUpright, engageDegrees) -> null
        else -> declined
    }

    /** Speeds the sensor up before engaging, or the turn's first tenth of a second reads at 60 ms. */
    fun nearsEngage(roll: Float, rest: Float, engageDegrees: Float): Boolean =
        lean(roll, rest) >= engageDegrees * WAKE_SHARE

    /** Lower line than [nearsEngage] so a trembling hand does not toggle the rate every reading. */
    fun backFromEngage(roll: Float, rest: Float, engageDegrees: Float): Boolean =
        lean(roll, rest) < engageDegrees * SLEEP_SHARE

    /** The display is held through the turn, so this decides the finish instead of Android. */
    fun commits(roll: Float, rest: Float): Boolean = lean(roll, rest) >= COMMIT_DEGREES

    fun overUpsideDown(roll: Float, upright: Float): Boolean = lean(roll, upright) > UPSIDE_DOWN_LEAN

    /** How far [roll] leans from [rest], the long way round never counting. */
    private fun lean(roll: Float, rest: Float): Float {
        val difference = abs(roll - rest) % 360f
        return if (difference > 180f) 360f - difference else difference
    }

    /** Where a turn engaged at [roll] from [rest] is headed: the side the hand leans to, or upright from a side. */
    fun towards(roll: Float, rest: Float): Float = if (rest != 0f) 0f else sign(roll).takeIf { it != 0f }?.times(QUARTER) ?: QUARTER

    /** [rest] at the engage angle so nothing jumps; [towards] is fixed at engage to avoid flips. */
    fun turned(roll: Float, rest: Float, towards: Float, engageDegrees: Float): Float {
        val progress = smoothstep(lean(roll, rest), engageDegrees, QUARTER - ARRIVE_SHORT)
        return rest + (towards - rest) * progress
    }

    /** The picture's angle and its speed in degrees per second while it follows the hand. */
    data class Motion(val degrees: Float, val velocity: Float)

    /** Critically damped spring: lags slightly, never overshoots, swallows jitter. */
    fun follow(current: Motion, target: Float, elapsedSeconds: Float): Motion {
        // Sub-steps keep the integration stable through a long frame.
        val steps = maxOf(1, (elapsedSeconds / MAX_STEP_SECONDS).toInt() + 1)
        val step = elapsedSeconds / steps
        var degrees = current.degrees
        var velocity = current.velocity
        repeat(steps) {
            val pull = SPRING_RATE * SPRING_RATE * (target - degrees) - 2f * SPRING_RATE * velocity
            velocity += pull * step
            degrees += velocity * step
        }
        return Motion(degrees, velocity)
    }

    /** Sized so an ease-out from the current speed lands on [target] without speeding up or passing it. */
    fun glideFrom(current: Motion, target: Float): Pair<Motion, Float> {
        val gap = target - current.degrees
        if (gap * current.velocity <= 0f) return Motion(current.degrees, 0f) to MAX_GLIDE_SECONDS
        return current to minOf(3f * gap / current.velocity, MAX_GLIDE_SECONDS)
    }

    /** Cubic keeping the starting speed and coming to rest on [target]. */
    fun glide(from: Motion, target: Float, durationSeconds: Float, elapsedSeconds: Float): Motion {
        val s = (elapsedSeconds / durationSeconds).coerceIn(0f, 1f)
        val s2 = s * s
        val s3 = s2 * s
        val degrees = (2f * s3 - 3f * s2 + 1f) * from.degrees + (s3 - 2f * s2 + s) * durationSeconds * from.velocity + (3f * s2 - 2f * s3) * target
        val speed = ((6f * s2 - 6f * s) * from.degrees + (6f * s - 6f * s2) * target) / durationSeconds + (3f * s2 - 4f * s + 1f) * from.velocity
        return Motion(degrees, if (s >= 1f) 0f else speed)
    }

    /** 0 below [SHEET_FADE_START], 1 at [SHEET_FADE_END], eased between; 0 over upside down. */
    fun sheetFade(roll: Float, rest: Float): Float {
        if (rest != 0f && abs(roll) > QUARTER) return 0f
        // Upside down from upright Android never switches; the content stays.
        if (overUpsideDown(roll, rest)) return 0f
        return smoothstep(lean(roll, rest), SHEET_FADE_START, SHEET_FADE_END)
    }

    /** How far the veiled painting under an overlay has crossed to the new orientation at [overlayMix]. */
    fun paintingSwap(overlayMix: Float): Float = smoothstep(overlayMix, SWAP_START, SWAP_END)

    /** How much of the landscape picture shows at [degrees]: none upright, all on its side. */
    fun landscapeWeight(degrees: Float): Float = smoothstep(abs(degrees) / QUARTER, FADE_START, FADE_END)

    /** Scale needed for the turned picture to cover the screen. */
    fun cover(boxWidth: Float, boxHeight: Float, screenWidth: Float, screenHeight: Float, degrees: Float): Float {
        val radians = Math.toRadians(degrees.toDouble())
        val c = abs(cos(radians)).toFloat()
        val s = abs(sin(radians)).toFloat()
        return maxOf((screenWidth * c + screenHeight * s) / boxWidth, (screenWidth * s + screenHeight * c) / boxHeight)
    }
}
