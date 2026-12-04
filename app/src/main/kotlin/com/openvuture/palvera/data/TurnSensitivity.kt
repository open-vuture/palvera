package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R

/** Lean needed before the wallpaper turns, so a phone held askew to reach the top stays still. */
enum class TurnSensitivity(@StringRes val labelRes: Int, val engageDegrees: Float) {
    Low(R.string.wallpaper_turn_low, 58f),
    Normal(R.string.wallpaper_turn_normal, 50f),
    High(R.string.wallpaper_turn_high, 42f),
}
