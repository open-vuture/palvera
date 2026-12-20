package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.SlideshowInterval
import com.openvuture.palvera.data.SlideshowTrigger

/** The slideshow's own page: its switch on top, and once it is on, how and what it changes. */
fun LazyListScope.slideshowSection(context: SettingsContext) {
    item {
        val wallpaper = context.settings.wallpaper
        val isOn = wallpaper.trigger != SlideshowTrigger.Off

        SettingsGroup {
            FeatureRow(
                title = stringResource(R.string.wallpaper_slideshow),
                explanation = slideshowExplanation(),
                isOn = isOn,
                onTurnOn = { turnOnSlideshow(context) },
                onTurnOff = { context.wallpaper.onChange { it.copy(trigger = SlideshowTrigger.Off) } },
            )
            if (!isOn) return@SettingsGroup

            PopoutChoice(
                title = stringResource(R.string.wallpaper_slideshow_changes),
                options = SLIDESHOW_TRIGGERS,
                selected = wallpaper.trigger,
                labelOf = { stringResource(it.shortRes) },
                onSelect = { trigger -> context.wallpaper.onChange { it.copy(trigger = trigger) } },
            )
            if (wallpaper.trigger == SlideshowTrigger.Interval) {
                PopoutChoice(
                    title = stringResource(R.string.wallpaper_slideshow_every),
                    options = SlideshowInterval.entries,
                    selected = wallpaper.interval,
                    labelOf = { stringResource(it.shortRes) },
                    onSelect = { every -> context.wallpaper.onChange { it.copy(interval = every) } },
                )
            }
            SwitchRow(
                title = stringResource(R.string.wallpaper_new_on_turn),
                checked = wallpaper.newOnTurn,
                onChange = { on -> context.wallpaper.onChange { it.copy(newOnTurn = on) } },
            )
            SwitchRow(
                title = stringResource(R.string.wallpaper_shuffle),
                checked = wallpaper.shuffle,
                onChange = { on -> context.wallpaper.onChange { it.copy(shuffle = on) } },
            )
            // Only once there is a video to take or leave.
            if (wallpaper.entries.any { it.isVideo }) {
                SwitchRow(
                    title = stringResource(R.string.wallpaper_include_videos),
                    checked = wallpaper.includeLive,
                    onChange = { on -> context.wallpaper.onChange { it.copy(includeLive = on) } },
                )
            }
        }
    }
}

/** Off is the slideshow's own row; these are the ways it can run once it is on. */
private val SLIDESHOW_TRIGGERS = listOf(SlideshowTrigger.OnHomeReturn, SlideshowTrigger.Interval)

@Composable
internal fun slideshowExplanation(): List<String> = listOf(
    stringResource(R.string.wallpaper_slideshow_explain),
    stringResource(R.string.wallpaper_slideshow_explain_at_home),
    stringResource(R.string.wallpaper_slideshow_explain_timer),
    stringResource(R.string.wallpaper_slideshow_explain_new_on_turn),
    stringResource(R.string.wallpaper_slideshow_explain_experimental),
)

internal fun turnOnSlideshow(context: SettingsContext) = context.wallpaper.onChange { it.copy(trigger = SlideshowTrigger.Interval) }
