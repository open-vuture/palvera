package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.ui.DepthState
import com.openvuture.palvera.ui.components.LoadingIndicator
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.theme.Palvera

/** One On/Off row; finding the subject again sits in its popout. Applies to every picture, no preview. */
@Composable
internal fun DepthEffectRows(context: SettingsContext) {
    val wallpaper = context.settings.wallpaper
    // A video is never cut out: its subject moves every frame.
    val entry = wallpaper.onHome?.takeIf { !it.isVideo }
    FeatureRow(
        title = stringResource(R.string.wallpaper_depth_effect),
        explanation = listOf(stringResource(R.string.wallpaper_depth_explain)),
        isOn = wallpaper.depthEffect,
        onTurnOn = { context.wallpaper.onChange { it.copy(depthEffect = true) } },
        onTurnOff = { context.wallpaper.onChange { it.copy(depthEffect = false) } },
        actionWhenOn = entry?.let { { SubjectAction(context, context.wallpaper.depth, it.id) } },
    )
}

@Composable
private fun SubjectAction(context: SettingsContext, depth: DepthState, entryId: String) {
    val wide = Modifier.fillMaxWidth()
    when (depth) {
        is DepthState.Working -> Box(wide, contentAlignment = Alignment.Center) { LoadingIndicator(size = Palvera.space.xl) }
        // Putting the picture up again is what tells the effect the wall is ours once more.
        is DepthState.NotOurs -> {
            val target = context.settings.wallpaper.target.takeIf { it != WallpaperTarget.Lock } ?: WallpaperTarget.Home
            PopoutSecondaryButton(stringResource(R.string.wallpaper_depth_set_again), { context.wallpaper.onSet(entryId, target) }, icon = SettingsIcons.Retry, modifier = wide)
        }
        // A failure names its cause on the button; a tap tries again.
        is DepthState.Failed -> PopoutSecondaryButton(stringResource(depth.reason), context.wallpaper.onRecomputeDepth, icon = SettingsIcons.Retry, modifier = wide)
        is DepthState.NoSubject -> PopoutSecondaryButton(
            stringResource(R.string.wallpaper_depth_none_found_retry),
            context.wallpaper.onRecomputeDepth,
            icon = SettingsIcons.Retry,
            modifier = wide,
        )
        else -> PopoutSecondaryButton(stringResource(R.string.wallpaper_depth_find_again), context.wallpaper.onRecomputeDepth, icon = SettingsIcons.Retry, modifier = wide)
    }
}
