package com.openvuture.palvera.launcher.home

import androidx.annotation.StringRes
import com.openvuture.palvera.R

/** By window size, not device: covers foldables and split-screen without special cases. */
enum class ScreenForm(@StringRes val labelRes: Int, val storageKey: String) {
    NarrowPortrait(R.string.home_form_narrow_portrait, "narrow_portrait"),
    NarrowLandscape(R.string.home_form_narrow_landscape, "narrow_landscape"),
    WidePortrait(R.string.home_form_wide_portrait, "wide_portrait"),
    WideLandscape(R.string.home_form_wide_landscape, "wide_landscape"),
    ;

    /** Never seed from the other orientation, or its edits leak into this one. */
    fun seedSources(): List<ScreenForm> = when (this) {
        NarrowPortrait -> listOf(WidePortrait)
        NarrowLandscape -> listOf(WideLandscape)
        WidePortrait -> listOf(NarrowPortrait)
        WideLandscape -> listOf(NarrowLandscape)
    }

    /** The shapes held the other way, whose seeds this shape used to take. */
    fun formerCrossSources(): List<ScreenForm> = when (this) {
        NarrowPortrait -> listOf(NarrowLandscape, WidePortrait, WideLandscape)
        NarrowLandscape -> listOf(NarrowPortrait, WideLandscape, WidePortrait)
        WidePortrait -> listOf(WideLandscape, NarrowPortrait, NarrowLandscape)
        WideLandscape -> listOf(WidePortrait, NarrowPortrait, NarrowLandscape)
    }

    companion object {
        /** The boundary `WindowWidthSizeClass` draws between compact and medium. */
        const val WIDE_MIN_SHORT_SIDE_DP = 600f

        fun of(widthDp: Float, heightDp: Float): ScreenForm {
            val wide = minOf(widthDp, heightDp) >= WIDE_MIN_SHORT_SIDE_DP
            val portrait = heightDp >= widthDp
            return when {
                wide && portrait -> WidePortrait
                wide -> WideLandscape
                portrait -> NarrowPortrait
                else -> NarrowLandscape
            }
        }
    }
}
