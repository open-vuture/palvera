package com.openvuture.palvera.ui.wallpaper

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** Units are dp; rotation in degrees, clockwise positive; depth counts cards from the top. */
data class CardPlacement(
    val centerX: Float,
    val centerY: Float,
    val rotation: Float,
    val scale: Float,
    val alpha: Float,
    val shade: Float,
    val depth: Float,
)

/** A card's base size in dp, before the top card's lift. */
data class CardSize(val width: Float, val height: Float)

/** Upright: pivot beyond the right edge (left when mirrored); sideways: pivot below (above for Live). */
data class DeckLayout(val screenWidth: Float, val screenHeight: Float, val mirrored: Boolean = false) {
    val horizontal: Boolean = screenWidth > screenHeight

    /** The card before the top card's lift. Sideways it is shaped like the screen it would fill. */
    val card: CardSize = if (!horizontal) {
        DeckGeometry.portraitCard
    } else {
        val cardWidth = screenWidth * DeckGeometry.LANDSCAPE_TOP_SHARE / (1f + DeckGeometry.LANDSCAPE_LIFT)
        CardSize(width = cardWidth, height = cardWidth * screenHeight / screenWidth)
    }

    val lift: Float = if (horizontal) DeckGeometry.LANDSCAPE_LIFT else DeckGeometry.LIFT
    val radius: Float = if (horizontal) screenWidth * DeckGeometry.LANDSCAPE_RADIUS_SHARE else DeckGeometry.RADIUS

    val topX: Float = screenWidth / 2f
    val topY: Float = screenHeight * if (horizontal) DeckGeometry.LANDSCAPE_TOP_HEIGHT_SHARE else DeckGeometry.TOP_HEIGHT_SHARE

    /** The chord between two cards: how far a finger travels to move the deck by one. */
    val pxPerCard: Float = radius * sin(Math.toRadians(DeckGeometry.STEP_DEGREES.toDouble())).toFloat()
}

/** Equal cards on a circle around one pivot; top card lifted, three per side plus a faint fourth. */
object DeckGeometry {
    /** The circle the cards stand on, upright. */
    const val RADIUS = 540f

    /** Degrees between two cards. */
    const val STEP_DEGREES = 10f

    /** How far the top card comes out of the hand, toward the screen's middle. */
    const val PULL = 12f

    /** How much larger the top card is than the rest: 1.25 in the mockup, then 24 % more. */
    const val LIFT = 0.55f

    /** The approved mockup's card, for a screen held upright. */
    val portraitCard = CardSize(width = 180f, height = 380f)

    /** Matches roughly the upright top card's share of the long side. */
    const val LANDSCAPE_TOP_SHARE = 0.6f
    const val LANDSCAPE_LIFT = 0.7f

    /** Sideways, the circle's radius as a share of the screen's width (the mockup's 1100 of 844). */
    const val LANDSCAPE_RADIUS_SHARE = 1.3f

    /** The top card's middle, as a share of the screen's height. */
    const val TOP_HEIGHT_SHARE = 0.48f

    /** Sideways the top card stands higher, so its lower edge clears Static / Live. */
    const val LANDSCAPE_TOP_HEIGHT_SHARE = 0.42f

    /** Cards in full view on each side of the top one; past them the deck fades over [FADE_CARDS]. */
    const val SEATS = 3
    const val FADE_CARDS = 1.2f

    /** The first card behind is already dark, then deeper, so the top card stands alone. */
    fun shadeAt(distance: Float): Float =
        if (distance < 1f) distance * FIRST_SHADE else min(MAX_SHADE, FIRST_SHADE + SHADE_PER_CARD * (distance - 1f))

    const val FIRST_SHADE = 0.46f
    const val SHADE_PER_CARD = 0.12f
    const val MAX_SHADE = 0.8f

    /** Card [index] when the deck stands at [position] (a card index, fractional while it turns). */
    fun place(index: Int, position: Float, layout: DeckLayout): CardPlacement {
        val offset = index - position
        val distance = abs(offset)
        val angle = Math.toRadians((offset * STEP_DEGREES).toDouble())
        // 1 on the top card, 0 one step away: what makes the top card come out and grow.
        val near = max(0f, 1f - distance)
        val radius = layout.radius + PULL * near
        val reach = layout.radius + PULL
        val side = if (layout.mirrored) -1f else 1f
        val alpha = if (distance <= SEATS) 1f else max(0f, 1f - (distance - SEATS) / FADE_CARDS)
        val scale = 1f + layout.lift * near
        val shade = shadeAt(distance)
        if (layout.horizontal) {
            // The pivot below the screen (above for Live); later cards stand to the right.
            val pivotY = layout.topY + side * reach
            return CardPlacement(
                centerX = layout.topX + radius * sin(angle).toFloat(),
                centerY = pivotY - side * radius * cos(angle).toFloat(),
                rotation = side * offset * STEP_DEGREES,
                scale = scale,
                alpha = alpha,
                shade = shade,
                depth = distance,
            )
        }
        val pivotX = layout.topX + side * reach
        return CardPlacement(
            centerX = pivotX - side * radius * cos(angle).toFloat(),
            centerY = layout.topY + radius * sin(angle).toFloat(),
            // Positive offsets sit below the top card and lean the other way, as in a held fan.
            rotation = -side * offset * STEP_DEGREES,
            scale = scale,
            alpha = alpha,
            shade = shade,
            depth = distance,
        )
    }

    /** weight 1 is the full detent, 0 passes raw through (a fast spin). */
    fun ratchet(raw: Float, weight: Float): Float {
        val nearest = raw.roundToInt()
        val delta = raw - nearest
        val shaped = 0.5f * sign(delta) * (abs(delta) * 2f).pow(RATCHET_POWER)
        return nearest + delta + (shaped - delta) * weight.coerceIn(0f, 1f)
    }

    private const val RATCHET_POWER = 2.2f
}
