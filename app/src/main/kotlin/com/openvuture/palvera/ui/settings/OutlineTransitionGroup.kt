package com.openvuture.palvera.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.OutlineReveal
import com.openvuture.palvera.data.OutlineStyle

/** Only Palvera's live wallpaper draws the change, so the popout says so while it is not up. */
@Composable
internal fun OutlineTransitionRows(context: SettingsContext) {
    val wallpaper = context.settings.wallpaper
    val explanation = buildList {
        add(stringResource(R.string.wallpaper_outline_explain))
        if (!context.wallpaper.liveActive) add(stringResource(R.string.wallpaper_outline_needs_live))
    }
    FeatureRow(
        title = stringResource(R.string.wallpaper_outline_transition),
        explanation = explanation,
        isOn = wallpaper.outline,
        onTurnOn = {
            context.wallpaper.onChange { it.copy(outline = true) }
            // Turning it on starts preparing every picture's maps, which the notification follows.
            context.wallpaper.onAskNotifications()
        },
        onTurnOff = { context.wallpaper.onChange { it.copy(outline = false) } },
    )
    if (!wallpaper.outline) return
    PopoutChoice(
        title = stringResource(R.string.wallpaper_outline_the_subject),
        options = OutlineStyle.entries,
        selected = wallpaper.outlineStyle,
        labelOf = { stringResource(it.labelRes) },
        onSelect = { style -> context.wallpaper.onChange { it.copy(outlineStyle = style) } },
    )
    PopoutChoice(
        title = stringResource(R.string.wallpaper_outline_the_background),
        options = OutlineReveal.entries,
        selected = wallpaper.outlineReveal,
        labelOf = { stringResource(it.labelRes) },
        onSelect = { reveal -> context.wallpaper.onChange { it.copy(outlineReveal = reveal) } },
    )
}
