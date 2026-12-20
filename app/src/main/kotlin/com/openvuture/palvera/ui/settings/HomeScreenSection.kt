package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.AlphabetIconSize
import com.openvuture.palvera.data.DrawerSpacing
import com.openvuture.palvera.data.Hand

/** Layout and icon size are one subject, so they share one submenu. */
fun LazyListScope.homeScreenSection(context: SettingsContext) {
    alphabet(context)
    controls(context)
}

/** "Always visible" only shows once the strip is on; it means nothing otherwise. */
private fun LazyListScope.alphabet(context: SettingsContext) {
    val alphabet = context.settings.alphabet

    item {
        SettingsGroup(title = stringResource(R.string.settings_alphabet_strip), icon = SettingsIcons.Typeface) {
            FeatureRow(
                title = stringResource(R.string.settings_alphabet_strip),
                explanation = listOf(stringResource(R.string.settings_alphabet_strip_summary)),
                isOn = alphabet.enabled,
                onTurnOn = { context.onChange { it.copy(alphabet = it.alphabet.copy(enabled = true)) } },
                onTurnOff = { context.onChange { it.copy(alphabet = it.alphabet.copy(enabled = false)) } },
            )
            if (alphabet.enabled) {
                SwitchRow(
                    title = stringResource(R.string.settings_alphabet_always_visible),
                    checked = alphabet.alwaysVisible,
                    onChange = { value ->
                        context.onChange { it.copy(alphabet = it.alphabet.copy(alwaysVisible = value)) }
                    },
                )
                SegmentedChoice(
                    title = stringResource(R.string.settings_alphabet_icon_size),
                    options = AlphabetIconSize.entries,
                    selected = alphabet.iconSize,
                    labelOf = { stringResource(it.labelRes) },
                    onSelect = { size -> context.onChange { it.copy(alphabet = it.alphabet.copy(iconSize = size)) } },
                )
                SegmentedChoice(
                    title = stringResource(R.string.drawer_spacing),
                    options = DrawerSpacing.entries,
                    selected = alphabet.spacing,
                    labelOf = { stringResource(it.labelRes) },
                    onSelect = { choice -> context.onChange { it.copy(alphabet = it.alphabet.copy(spacing = choice)) } },
                )
            }
        }
    }
}

private fun LazyListScope.controls(context: SettingsContext) {
    val home = context.settings.homeScreen

    item {
        SettingsGroup(title = stringResource(R.string.settings_controls), icon = SettingsIcons.Tune) {
            SegmentedChoice(
                title = stringResource(R.string.settings_hand),
                options = Hand.entries,
                selected = home.hand,
                labelOf = { stringResource(it.labelRes) },
                onSelect = { hand -> context.onChange { it.copy(homeScreen = it.homeScreen.copy(hand = hand)) } },
            )
            SwitchRow(
                title = stringResource(R.string.settings_blur_wallpaper),
                checked = home.blurWallpaper,
                onChange = { value ->
                    context.onChange {
                        it.copy(homeScreen = it.homeScreen.copy(blurWallpaper = value))
                    }
                },
            )
            SwitchRow(
                title = stringResource(R.string.settings_hide_status_bar),
                checked = home.hideStatusBar,
                onChange = { value ->
                    context.onChange {
                        it.copy(homeScreen = it.homeScreen.copy(hideStatusBar = value))
                    }
                },
            )
        }
    }
}
