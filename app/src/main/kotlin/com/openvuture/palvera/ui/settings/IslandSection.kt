package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.IslandSettings
import com.openvuture.palvera.data.Settings

/** The master switch is the section: with it off, nothing below is shown. */
fun LazyListScope.islandSection(context: SettingsContext) {
    item {
        val island = context.settings.island

        SettingsGroup(title = stringResource(R.string.island_title), icon = SettingsIcons.Island) {
            IslandPreview(island)

            FeatureRow(
                title = stringResource(R.string.island_show),
                explanation = buildList {
                    add(stringResource(R.string.island_show_summary))
                    if (!context.island.isServiceEnabled) add(stringResource(R.string.island_needs_service))
                },
                isOn = island.enabled,
                onTurnOn = { context.enableIsland(true) },
                onTurnOff = { context.enableIsland(false) },
            )
        }
    }

    if (!context.settings.island.enabled) return

    item {
        val island = context.settings.island

        SettingsGroup(title = stringResource(R.string.island_what_it_shows), icon = SettingsIcons.Eye) {
            SwitchRow(
                title = stringResource(R.string.island_music),
                checked = island.showMedia,
                onChange = { on -> context.onIsland { it.copy(showMedia = on) } },
            )
            SwitchRow(
                title = stringResource(R.string.island_charging),
                checked = island.showCharging,
                onChange = { on -> context.onIsland { it.copy(showCharging = on) } },
            )
            SwitchRow(
                title = stringResource(R.string.island_alarms),
                checked = island.showAlarms,
                onChange = { on -> context.onIsland { it.copy(showAlarms = on) } },
            )
            SwitchRow(
                title = stringResource(R.string.island_notifications),
                checked = island.showNotifications,
                onChange = { on -> context.enableNotifications(on) },
            )
        }
    }

    item {
        val island = context.settings.island

        SettingsGroup(title = stringResource(R.string.island_behaviour), icon = SettingsIcons.Tune) {
            FeatureRow(
                title = stringResource(R.string.island_lock_screen),
                explanation = listOf(stringResource(R.string.island_lock_screen_summary)),
                isOn = island.onLockScreen,
                onTurnOn = { context.onIsland { it.copy(onLockScreen = true) } },
                onTurnOff = { context.onIsland { it.copy(onLockScreen = false) } },
            )
            FeatureRow(
                title = stringResource(R.string.island_queue),
                explanation = listOf(stringResource(R.string.island_queue_summary)),
                isOn = island.queueEvents,
                onTurnOn = { context.onIsland { it.copy(queueEvents = true) } },
                onTurnOff = { context.onIsland { it.copy(queueEvents = false) } },
            )
            SwitchRow(
                title = stringResource(R.string.island_hide_landscape),
                checked = island.hideInLandscape,
                onChange = { on -> context.onIsland { it.copy(hideInLandscape = on) } },
            )
            PopoutChoice(
                title = stringResource(R.string.island_open_duration),
                options = COMPACT_SECONDS,
                selected = island.compactSeconds,
                labelOf = { stringResource(R.string.island_seconds, it) },
                onSelect = { seconds -> context.onIsland { it.copy(compactSeconds = seconds) } },
            )
        }
    }

    item {
        val island = context.settings.island

        SettingsGroup(title = stringResource(R.string.island_size_position), icon = SettingsIcons.Ruler) {
            // Steppers, not sliders: the number matters and a target shape wants one-step nudges.
            StepperRow(
                title = stringResource(R.string.island_width),
                value = island.widthOrDerived(),
                range = IslandSettings.WIDTH_RANGE,
                step = IslandSettings.STEP_DP,
                // Automatic says so where the number would be: nothing goes under the name.
                valueLabel = { if (island.widthDp == IslandSettings.AUTOMATIC) stringResource(R.string.common_auto) else stringResource(R.string.island_value_dp, it) },
                onChange = { width -> context.onIsland { it.copy(widthDp = width) } },
            )
            StepperRow(
                title = stringResource(R.string.island_height),
                value = island.heightOrDerived(),
                range = IslandSettings.HEIGHT_RANGE,
                step = IslandSettings.STEP_DP,
                valueLabel = { if (island.heightDp == IslandSettings.AUTOMATIC) stringResource(R.string.common_auto) else stringResource(R.string.island_value_dp, it) },
                onChange = { height -> context.onIsland { it.copy(heightDp = height) } },
            )
            StepperRow(
                title = stringResource(R.string.island_move_sideways),
                value = island.offsetXDp,
                range = IslandSettings.OFFSET_RANGE,
                step = IslandSettings.STEP_DP,
                valueLabel = { stringResource(R.string.island_value_dp, it) },
                onChange = { offset -> context.onIsland { it.copy(offsetXDp = offset) } },
            )
            StepperRow(
                title = stringResource(R.string.island_move_vertical),
                value = island.offsetYDp,
                range = IslandSettings.OFFSET_RANGE,
                step = IslandSettings.STEP_DP,
                valueLabel = { stringResource(R.string.island_value_dp, it) },
                onChange = { offset -> context.onIsland { it.copy(offsetYDp = offset) } },
            )

            // Only offered once there is something to undo.
            if (!island.isPlacementAutomatic) {
                NavigationRow(
                    title = stringResource(R.string.island_back_to_automatic),
                    onClick = {
                        context.onIsland {
                            it.copy(
                                widthDp = IslandSettings.AUTOMATIC,
                                heightDp = IslandSettings.AUTOMATIC,
                                offsetXDp = 0,
                                offsetYDp = 0,
                            )
                        }
                    },
                )
            }
        }
    }
}

internal fun SettingsContext.onIsland(change: (IslandSettings) -> IslandSettings) {
    onChange { settings: Settings -> settings.copy(island = change(settings.island)) }
}

/** Opens Android's accessibility screen instead of storing a true that would draw nothing. */
private fun SettingsContext.enableIsland(wanted: Boolean) {
    if (wanted && !island.isServiceEnabled) {
        island.onOpenServiceSettings()
        return
    }

    island.onEnabledChanged(wanted)
}

private fun SettingsContext.enableNotifications(wanted: Boolean) {
    if (wanted && !island.hasNotificationAccess) {
        island.onRequestNotificationAccess()
        return
    }

    onIsland { it.copy(showNotifications = wanted) }
}

/** The whole range the settings type allows, so the choice cannot produce an invalid value. */
private val COMPACT_SECONDS =
    (IslandSettings.MIN_COMPACT_SECONDS..IslandSettings.MAX_COMPACT_SECONDS step 2).toList()

/** Stored width, or the range's middle to nudge from; the derived width needs the device camera. */
private fun IslandSettings.widthOrDerived(): Int =
    widthDp.takeIf { it != IslandSettings.AUTOMATIC } ?: DEFAULT_WIDTH_DP

private fun IslandSettings.heightOrDerived(): Int =
    heightDp.takeIf { it != IslandSettings.AUTOMATIC } ?: DEFAULT_HEIGHT_DP

/** Close to what the derivation produces on a phone with a punch hole. */
private const val DEFAULT_WIDTH_DP = 128
private const val DEFAULT_HEIGHT_DP = 48
