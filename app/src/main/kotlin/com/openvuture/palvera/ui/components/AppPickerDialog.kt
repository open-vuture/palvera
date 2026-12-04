package com.openvuture.palvera.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.OverlayMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** Picks one installed app; secondaryLabel names the caller's escape hatch. */
@Composable
fun AppPickerDialog(
    title: String,
    apps: List<SearchResult.App>,
    appearanceKey: Any,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    selectedKey: String? = null,
) {
    // Chosen first, written on Save, like every other popout.
    var inHand by rememberSaveable(selectedKey) { mutableStateOf(selectedKey) }
    val colors = MaterialTheme.colorScheme
    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = GridMetrics.cell),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = OverlayMetrics.maxListHeight),
                contentPadding = PaddingValues(vertical = Palvera.space.sm),
                horizontalArrangement = Arrangement.spacedBy(GridMetrics.gutter),
                verticalArrangement = Arrangement.spacedBy(GridMetrics.gutter),
            ) {
                items(apps, key = { it.app.componentKey }) { candidate ->
                    val key = candidate.app.componentKey
                    // The one in hand stands on a lift; the accent would swallow its label.
                    Box(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .background(if (key == inHand) colors.surfaceContainerHighest else Color.Transparent),
                    ) {
                        AppIcon(
                            label = candidate.app.label,
                            icon = rememberAppIcon(key, GridMetrics.icon, appearanceKey),
                            iconSize = GridMetrics.icon,
                            onClick = { inHand = key },
                            onLongClick = null,
                            labelOnWallpaper = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (secondaryLabel != null && onSecondary != null) {
                PopoutSecondaryButton(secondaryLabel, onSecondary)
            }
            PopoutButton(stringResource(R.string.common_save), { inHand?.let(onPick) }, enabled = inHand != null)
        },
        dismissButton = {
            PopoutSecondaryButton(stringResource(R.string.common_cancel), onDismiss)
        },
    )
}
