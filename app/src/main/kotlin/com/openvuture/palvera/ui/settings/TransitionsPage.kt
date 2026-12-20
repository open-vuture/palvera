package com.openvuture.palvera.ui.settings

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.TransitionEffect
import com.openvuture.palvera.data.TransitionGroup
import com.openvuture.palvera.data.TransitionKind
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.ui.components.PopoutSwitchButton
import com.openvuture.palvera.ui.components.PopoutDialog
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.theme.Palvera

private enum class TransitionTab(@StringRes val labelRes: Int) {
    Normal(R.string.wallpaper_transition_kind_normal),
    Outline(R.string.wallpaper_transition_kind_depth),
    Ascii(R.string.wallpaper_transition_kind_ascii),
}

private class TransitionSection(@StringRes val titleRes: Int?, val effects: List<TransitionEffect>)

private fun TransitionTab.sections(): List<TransitionSection> = when (this) {
    TransitionTab.Normal -> listOf(TransitionSection(null, TransitionEffect.of(TransitionKind.Normal)))
    TransitionTab.Outline -> listOf(
        TransitionSection(TransitionGroup.Subject.labelRes, TransitionEffect.of(TransitionKind.Depth, TransitionGroup.Subject)),
        TransitionSection(TransitionGroup.Background.labelRes, TransitionEffect.of(TransitionKind.Depth, TransitionGroup.Background)),
        TransitionSection(TransitionKind.Special.labelRes, TransitionEffect.of(TransitionKind.Special)),
    )
    TransitionTab.Ascii -> listOf(TransitionSection(null, TransitionEffect.of(TransitionKind.Ascii)))
}

/** Every change kind in a tab; each effect opens a popout that plays it and switches it. */
@Composable
fun TransitionsPage(context: SettingsContext, title: String, listState: LazyListState, modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableStateOf(TransitionTab.Normal) }
    var open by rememberSaveable { mutableStateOf<TransitionEffect?>(null) }
    val needsDepth = tab == TransitionTab.Outline && !context.settings.wallpaper.depthEffect

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = Palvera.space.sm, bottom = Palvera.space.xxl),
    ) {
        item { SettingsHero(title, icon = SettingsSection.Transitions.icon) }
        item {
            ChoiceChips(
                options = TransitionTab.entries,
                selected = tab,
                labelOf = { stringResource(it.labelRes) },
                onSelect = { tab = it },
                modifier = Modifier
                    .padding(horizontal = Palvera.space.lg)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small)
                    .padding(TABS_INSET),
            )
        }
        if (needsDepth) {
            item { NeedsDepthEffect(context) }
            return@LazyColumn
        }
        // A list without a heading would sit right under the tabs; the groups below a heading get their own air.
        if (tab.sections().first().titleRes == null) item { Spacer(Modifier.height(Palvera.space.md)) }
        items(tab.sections()) { section ->
            SettingsGroup(title = section.titleRes?.let { stringResource(it) }) {
                for (effect in section.effects) {
                    NavigationRow(
                        title = stringResource(effect.labelRes),
                        onClick = { open = effect },
                        trailing = { StateAndChevron(context.settings.wallpaper.transitions.isOn(effect)) },
                    )
                }
            }
        }
    }

    open?.let { effect -> TransitionPopout(context, effect, onClose = { open = null }) }
}

@Composable
private fun NeedsDepthEffect(context: SettingsContext) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.lg)
            .padding(top = Palvera.space.xl)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small)
            .padding(Palvera.space.xl),
        verticalArrangement = Arrangement.spacedBy(Palvera.space.lg),
    ) {
        Text(stringResource(R.string.wallpaper_outline_needs_depth))
        Text(stringResource(R.string.wallpaper_outline_depth_finds))
        PopoutSwitchButton(
            isOn = false,
            onClick = {
                context.wallpaper.onChange { it.copy(depthEffect = true) }
                // Turning it on starts preparing every picture, which the notification follows.
                context.wallpaper.onAskNotifications()
            },
            modifier = Modifier.fillMaxWidth().padding(top = Palvera.space.sm),
        )
    }
}

@Composable
private fun TransitionPopout(context: SettingsContext, effect: TransitionEffect, onClose: () -> Unit) {
    val isOn = context.settings.wallpaper.transitions.isOn(effect)
    PopoutDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(effect.labelRes)) },
        text = {
            val orientation = if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) WallpaperOrientation.Landscape else WallpaperOrientation.Portrait
            val (width, height) = context.wallpaper.canvasFor(orientation)
            TransitionPreview(effect, context.wallpaper.playTransition, width.toFloat() / height, Modifier.fillMaxWidth())
        },
        confirmButton = {
            PopoutSwitchButton(isOn, {
                onClose()
                context.wallpaper.onChange { it.copy(transitions = it.transitions.with(effect, !isOn)) }
            })
        },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_close), onClose) },
    )
}

private val TABS_INSET = 12.dp
