package com.openvuture.palvera.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.ui.DepthState
import com.openvuture.palvera.ui.components.LoadingIndicator
import com.openvuture.palvera.ui.theme.Palvera

/** One On/Off row plus the found subject once on; applies to every picture, no preview. */
@Composable
internal fun DepthEffectRows(context: SettingsContext) {
    val wallpaper = context.settings.wallpaper
    FeatureRow(
        title = stringResource(R.string.wallpaper_depth_effect),
        explanation = listOf(stringResource(R.string.wallpaper_depth_explain)),
        isOn = wallpaper.depthEffect,
        onTurnOn = { context.wallpaper.onChange { it.copy(depthEffect = true) } },
        onTurnOff = { context.wallpaper.onChange { it.copy(depthEffect = false) } },
    )
    if (!wallpaper.depthEffect) return
    // A video is never cut out: its subject moves every frame.
    val entry = wallpaper.onHome ?: return
    if (entry.isVideo) return
    SubjectRow(context, context.wallpaper.depth, entry.id)
}

@Composable
private fun SubjectRow(context: SettingsContext, depth: DepthState, entryId: String) {
    when (depth) {
        is DepthState.Working -> NavigationRow(
            title = stringResource(R.string.wallpaper_depth_finding),
            trailing = { LoadingIndicator(size = Palvera.space.lg) },
            onClick = null,
        )
        // Putting the picture up again is what tells the effect the wall is ours once more.
        is DepthState.NotOurs -> {
            val target = context.settings.wallpaper.target.takeIf { it != WallpaperTarget.Lock } ?: WallpaperTarget.Home
            NavigationRow(stringResource(R.string.wallpaper_depth_set_again), trailing = { RetrySign() }, onClick = { context.wallpaper.onSet(entryId, target) })
        }
        // A failure names its cause in the row itself; a tap tries again.
        is DepthState.Failed -> NavigationRow(stringResource(depth.reason), trailing = { RetrySign() }, onClick = context.wallpaper.onRecomputeDepth)
        else -> NavigationRow(
            title = stringResource(R.string.wallpaper_depth_find_again),
            value = if (depth is DepthState.NoSubject) stringResource(R.string.wallpaper_depth_none_found) else null,
            trailing = { RetrySign() },
            onClick = context.wallpaper.onRecomputeDepth,
        )
    }
}

@Composable
private fun RetrySign() {
    Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}
