package com.openvuture.palvera.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.ColorSource
import com.openvuture.palvera.data.ThemeMode
import com.openvuture.palvera.ui.FontTarget

fun LazyListScope.appearanceSection(context: SettingsContext, appearanceKey: Any) {
    item {
        val appearance = context.settings.appearance

        SettingsGroup(title = stringResource(R.string.settings_colours), icon = SettingsIcons.Droplet) {
            SegmentedChoice(
                title = stringResource(R.string.settings_colour_source),
                options = ColorSource.entries,
                selected = appearance.colorSource,
                labelOf = { stringResource(it.shortRes) },
                onSelect = { choice ->
                    context.onChange {
                        it.copy(appearance = it.appearance.copy(colorSource = choice))
                    }
                },
            )
            when (appearance.colorSource) {
                ColorSource.Custom -> OwnAccentRow(appearance.customAccent) { colour ->
                    context.onChange { it.copy(appearance = it.appearance.copy(customAccent = colour)) }
                }
                ColorSource.Wallpaper -> WallpaperStrengthRow(appearance.wallpaperStrength) { strength ->
                    context.onChange { it.copy(appearance = it.appearance.copy(wallpaperStrength = strength)) }
                }
            }
            SegmentedChoice(
                title = stringResource(R.string.settings_theme),
                options = ThemeMode.entries,
                selected = appearance.theme,
                labelOf = { stringResource(it.shortRes) },
                onSelect = { choice ->
                    context.onChange { it.copy(appearance = it.appearance.copy(theme = choice)) }
                },
            )
        }
    }

    item { IconsGroup(context, appearanceKey) }
    item { FontsGroup(context) }
}

@Composable
private fun FontsGroup(context: SettingsContext) {
    val appearance = context.settings.appearance

    SettingsGroup(title = stringResource(R.string.settings_fonts), icon = SettingsIcons.Typeface) {
        for (role in FontTarget.entries) {
            FontPicker(
                title = stringResource(role.titleRes()),
                selected = if (role == FontTarget.Headings) appearance.headingFont else appearance.bodyFont,
                onSelect = { font -> context.onChange { role.applyTo(it, font) } },
                onUpload = { context.onUploadFont(role) },
                onDeleteFont = context.onDeleteFont,
                sample = if (role == FontTarget.Headings) HEADING_SAMPLE else FONT_SAMPLE,
            )
        }
    }
}

@StringRes
private fun FontTarget.titleRes(): Int = when (this) {
    FontTarget.Headings -> R.string.settings_font_headings
    FontTarget.Text -> R.string.settings_font_text
}

/** A heading is judged on a word set large, the product's own name. */
private const val HEADING_SAMPLE = "Palvera"
