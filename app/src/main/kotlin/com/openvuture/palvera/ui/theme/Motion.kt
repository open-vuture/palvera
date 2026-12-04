package com.openvuture.palvera.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/** Direct manipulation uses springs, everything else short tweens (docs/style-guide.md). */
object Motion {

    /** Material 3's emphasised curves. Fast out of the gate, settled by the end. */
    val EmphasisedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasisedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Reveal: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    const val QUICK_MS = 180
    const val SHEET_MS = 250

    /** Widgets coming back after a wallpaper change or a turn: long enough to read as a focus pull, not a pop. */
    const val REVEAL_MS = 550

    /** State changes: a colour, an alpha, a size. Under the 200ms the style guide sets. */
    fun <T> quick(): FiniteAnimationSpec<T> = tween(QUICK_MS, easing = Standard)

    /** Something arriving on screen: a sheet, a menu, a screen transition. */
    fun <T> entering(): FiniteAnimationSpec<T> = tween(SHEET_MS, easing = EmphasisedDecelerate)

    /** Something leaving. Shorter than arriving, so dismissal never feels sticky. */
    fun <T> leaving(): FiniteAnimationSpec<T> = tween(QUICK_MS, easing = EmphasisedAccelerate)

    /** Eased in and out: a front-loaded curve lost its first frames to the post-turn layout and jumped. */
    fun <T> reveal(): FiniteAnimationSpec<T> = tween(REVEAL_MS, easing = Reveal)

    /** The widgets back after a turn of the phone: the picture did not change, so no slow arrival. */
    fun <T> turnReveal(): FiniteAnimationSpec<T> = tween(TURN_REVEAL_MS, easing = Reveal)

    const val TURN_REVEAL_MS = 250

    /** Even ease: a front-loaded curve made the icons pop in; fade out follows the hand instead. */
    const val TURN_FADE_IN_MS = 450

    const val TURN_FADE_IN_QUICK_MS = 300

    /** Symmetric: no share of the fade lands in its first frames. */
    private val TurnFadeIn: Easing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)

    /** Shorter the faster the hand turned, between [SLOW_TURN] and [QUICK_TURN]. */
    fun <T> turnFadeIn(handDegreesPerSecond: Float): FiniteAnimationSpec<T> {
        val quickness = ((handDegreesPerSecond - SLOW_TURN) / (QUICK_TURN - SLOW_TURN)).coerceIn(0f, 1f)
        val millis = TURN_FADE_IN_MS + (TURN_FADE_IN_QUICK_MS - TURN_FADE_IN_MS) * quickness
        return tween(millis.toInt(), easing = TurnFadeIn)
    }

    private const val SLOW_TURN = 150f
    private const val QUICK_TURN = 500f

    /** Critically damped spring for handover: an accelerate curve hesitated right where the finger let go. */
    fun settle(): FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
        // Default threshold ends the spring with a visible jump on a phone-sized panel.
        visibilityThreshold = SETTLE_THRESHOLD,
    )

    fun <T> lift(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    private const val SETTLE_THRESHOLD = 0.001f
}
