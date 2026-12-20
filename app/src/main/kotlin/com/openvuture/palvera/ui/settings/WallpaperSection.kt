package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.SlideshowTrigger
import com.openvuture.palvera.data.TurnSensitivity
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.ui.theme.Palvera

/** A feature needing explanation is a FeatureRow (On/Off) with its options below once on. */
fun LazyListScope.wallpaperSection(context: SettingsContext, onOpenPage: (SettingsSection) -> Unit) {
    item {
        val wallpaper = context.settings.wallpaper

        SettingsGroup(title = stringResource(R.string.wallpaper_pictures), icon = SettingsIcons.Wallpaper) {
            // Each orientation's library has a screen of its own; here only its row and count.
            for ((orientation, gallery) in GALLERIES) {
                val count = wallpaper.entriesFor(orientation).size
                NavigationRow(
                    title = stringResource(orientation.labelRes),
                    value = pluralStringResource(R.plurals.wallpaper_picture_count, count, count),
                    onClick = { onOpenPage(gallery) },
                )
            }

            // Where a tap on a picture puts it, here and in the corner menu's deck.
            SegmentedChoice(
                title = stringResource(R.string.wallpaper_picker_sets),
                options = PICKER_TARGETS,
                selected = wallpaper.pickerTarget(),
                labelOf = { stringResource(if (it == WallpaperTarget.Home) R.string.wallpaper_target_home else R.string.wallpaper_picker_home_and_lock) },
                onSelect = { target -> context.wallpaper.onChange { it.copy(target = target) } },
            )

            SlideshowRow(context, onOpenPage)
        }
    }

    item {
        SettingsGroup(title = stringResource(R.string.wallpaper_effects), icon = SettingsIcons.Depth) {
            LiveWallpaperRows(context)
            TransitionRows(context, onOpenPage)
            if (context.settings.wallpaper.entries.isNotEmpty()) DepthEffectRows(context)
        }
    }
}

/** Palvera's own engine, and once it is up, how far the phone leans before the picture turns. */
@Composable
private fun LiveWallpaperRows(context: SettingsContext) {
    // The system preview turns it on; a still written to the home screen turns it off.
    FeatureRow(
        title = stringResource(R.string.wallpaper_live),
        explanation = listOf(stringResource(R.string.wallpaper_live_explain_engine), stringResource(R.string.wallpaper_live_explain_what)),
        isOn = context.wallpaper.liveActive,
        onTurnOn = context.wallpaper.onLiveWallpaper,
        onTurnOff = context.wallpaper.onTurnOffLive,
    )
    if (!context.wallpaper.liveActive) return
    PopoutChoice(
        title = stringResource(R.string.wallpaper_turn_sensitivity),
        options = TurnSensitivity.entries,
        selected = context.settings.wallpaper.turnSensitivity,
        labelOf = { stringResource(it.labelRes) },
        onSelect = { sensitivity -> context.wallpaper.onChange { it.copy(turnSensitivity = sensitivity) } },
        explanation = listOf(stringResource(R.string.wallpaper_turn_explain)),
    )
}

/** Only offered once one orientation has more than one picture to turn through; its options live on its own page. */
@Composable
private fun SlideshowRow(context: SettingsContext, onOpenPage: (SettingsSection) -> Unit) {
    val wallpaper = context.settings.wallpaper
    if (WallpaperOrientation.entries.none { wallpaper.entriesFor(it).size > 1 }) return
    FeaturePageRow(
        title = stringResource(R.string.wallpaper_slideshow),
        explanation = slideshowExplanation(),
        isOn = wallpaper.trigger != SlideshowTrigger.Off,
        onTurnOn = { turnOnSlideshow(context) },
        onOpenPage = { onOpenPage(SettingsSection.Slideshow) },
        // Not finished yet: said on the row so nobody takes it for done.
        experimental = true,
    )
}

private val GALLERIES = listOf(
    WallpaperOrientation.Portrait to SettingsSection.PortraitGallery,
    WallpaperOrientation.Landscape to SettingsSection.LandscapeGallery,
)
