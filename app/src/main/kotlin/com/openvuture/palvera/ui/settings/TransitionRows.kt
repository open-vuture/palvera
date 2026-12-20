package com.openvuture.palvera.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.TransitionEffect
import com.openvuture.palvera.data.TransitionSpeed

/** Only Palvera's live wallpaper draws a change, so these rows wait for it. */
@Composable
internal fun TransitionRows(context: SettingsContext, onOpenPage: (SettingsSection) -> Unit) {
    if (!context.wallpaper.liveActive) return
    val transitions = context.settings.wallpaper.transitions
    // Outline changes run only with the depth effect; counting them without it would promise changes that never come.
    val onCount = TransitionEffect.entries.count { transitions.isOn(it) && (context.settings.wallpaper.depthEffect || !it.kind.needsOutline) }
    NavigationRow(
        title = stringResource(R.string.wallpaper_transitions),
        value = pluralStringResource(R.plurals.common_count_on, onCount, onCount),
        onClick = { onOpenPage(SettingsSection.Transitions) },
    )
    PopoutChoice(
        title = stringResource(R.string.wallpaper_transition_speed),
        options = TransitionSpeed.entries,
        selected = transitions.speed,
        labelOf = { stringResource(it.labelRes) },
        onSelect = { speed -> context.wallpaper.onChange { it.copy(transitions = it.transitions.copy(speed = speed)) } },
    )
}
