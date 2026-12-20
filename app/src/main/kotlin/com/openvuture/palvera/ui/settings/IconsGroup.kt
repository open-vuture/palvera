package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.IconShape
import com.openvuture.palvera.data.IconStyleChoice
import com.openvuture.palvera.launcher.InstalledApp
import com.openvuture.palvera.ui.components.rememberAppIcon
import com.openvuture.palvera.ui.theme.Palvera

/** Live preview row: asks the menu's loader, so it redraws with every switch below. */
@Composable
internal fun IconsGroup(context: SettingsContext, appearanceKey: Any) {
    val appearance = context.settings.appearance
    val icons = context.icons
    var pickingPack by rememberSaveable { mutableStateOf(false) }

    SettingsGroup(title = stringResource(R.string.settings_icons), icon = SettingsIcons.Shape) {
        PreviewWell { LiveIconRow(icons.previewApps.take(LIVE_ROW_APPS), appearanceKey) }

        // A shape is judged at a glance, so every one is shown, not put behind a popout.
        SampleStrip(
            title = stringResource(R.string.settings_shape),
            options = IconShape.entries,
            selected = appearance.iconShape,
            labelOf = { stringResource(it.labelRes) },
            sampleOf = icons.shapeSample,
            refreshKey = icons.previewApps to appearanceKey,
            placeholder = { shape -> OutlinePlaceholder(shape.composeShape()) },
            onSelect = { shape -> context.onChange { it.copy(appearance = it.appearance.copy(iconShape = shape)) } },
        )
        NavigationRow(
            title = stringResource(R.string.settings_icon_pack),
            value = icons.packLabel ?: stringResource(R.string.settings_icon_pack_none),
            onClick = { pickingPack = true },
        )
        SwitchRow(
            title = stringResource(R.string.settings_themed_icons),
            checked = appearance.themedIcons,
            onChange = { value -> context.onChange { it.copy(appearance = it.appearance.copy(themedIcons = value)) } },
        )

        // Only means anything once the icons are themed at all.
        if (appearance.themedIcons) {
            SampleStrip(
                title = stringResource(R.string.settings_icon_style),
                options = IconStyleChoice.entries,
                selected = appearance.iconStyle,
                labelOf = { stringResource(it.labelRes) },
                sampleOf = icons.styleSample,
                refreshKey = icons.previewApps to appearanceKey,
                placeholder = { OutlinePlaceholder(appearance.iconShape.composeShape()) },
                onSelect = { style -> context.onChange { it.copy(appearance = it.appearance.copy(iconStyle = style)) } },
            )
            SwitchRow(
                title = stringResource(R.string.settings_tint_older_icons),
                checked = appearance.tintUnthemedIcons,
                onChange = { value ->
                    context.onChange { it.copy(appearance = it.appearance.copy(tintUnthemedIcons = value)) }
                },
            )
        }
        NotificationDotsRow(context)
    }

    if (pickingPack) {
        IconPackPicker(setup = icons, selected = appearance.iconPack, onDismiss = { pickingPack = false })
    }
}

/** Stored on even without access, so the dots appear as soon as Android's list says yes. */
@Composable
private fun NotificationDotsRow(context: SettingsContext) {
    val hasAccess = context.island.hasNotificationAccess
    FeatureRow(
        title = stringResource(R.string.settings_notification_dots),
        explanation = listOf(
            stringResource(R.string.settings_notification_dots_what),
            stringResource(R.string.settings_notification_dots_access),
        ),
        isOn = context.settings.appearance.notificationDots,
        valueWhenOn = if (hasAccess) null else stringResource(R.string.settings_notification_dots_no_access),
        onTurnOn = {
            context.onChange { it.copy(appearance = it.appearance.copy(notificationDots = true)) }
            if (!hasAccess) context.island.onRequestNotificationAccess()
        },
        onTurnOff = { context.onChange { it.copy(appearance = it.appearance.copy(notificationDots = false)) } },
    )
}

/** The apps as the launcher draws them now; a slot keeps its size while its bitmap renders. */
@Composable
private fun LiveIconRow(apps: List<InstalledApp>, appearanceKey: Any) {
    IconRow(count = apps.size) { index ->
        rememberAppIcon(apps[index].componentKey, PREVIEW_ICON, appearanceKey)?.asImageBitmap()
    }
}

@Composable
private fun IconRow(count: Int, iconAt: @Composable (Int) -> ImageBitmap?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            Box(modifier = Modifier.size(PREVIEW_ICON)) {
                iconAt(index)?.let { Image(it, contentDescription = null, modifier = Modifier.size(PREVIEW_ICON)) }
            }
        }
    }
}

/** A lift above the card, not a well: dark plates on `surface` were same-on-same. */
@Composable
private fun PreviewWell(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // The group's tile is its ground; a well of its own inside it read as a second background.
            .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.lg),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Five across, like the corner menu on a phone. */
private const val LIVE_ROW_APPS = 5

/** About the size they have in the corner menu, five across a phone. */
private val PREVIEW_ICON: Dp = 52.dp
