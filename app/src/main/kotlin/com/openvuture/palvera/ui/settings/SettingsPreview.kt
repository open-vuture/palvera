package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import com.openvuture.palvera.data.DrawerSpacing
import com.openvuture.palvera.launcher.InstalledApp
import com.openvuture.palvera.ui.components.rememberAppIcon
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** Draws the setting at its real size: a number like `56dp` cannot be pictured. */
@Composable
fun IconSizePreview(
    columns: Int,
    spacing: DrawerSpacing,
    showLabels: Boolean,
    /** The user's own apps, drawn as the drawer will draw them; one row of [columns]. */
    samples: List<InstalledApp>,
    appearanceKey: Any,
    modifier: Modifier = Modifier,
) {
    PreviewFrame(modifier = modifier) {
        BoxWithConstraints {
            // One drawer row at card width; icon size follows from count and air as on the phone.
            val cell = GridMetrics.drawerPitch(maxWidth, columns)
            val icon = cell * spacing.iconShare

            Row(verticalAlignment = Alignment.Top) {
                for (app in samples.take(columns)) {
                    Column(
                        // The drawer's 4dp name inset, so long names stay apart here too.
                        modifier = Modifier.width(cell).padding(horizontal = Palvera.space.xs),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // The slot keeps its size while the bitmap renders, so nothing moves.
                        Box(modifier = Modifier.size(icon)) {
                            rememberAppIcon(app.componentKey, icon, appearanceKey)?.let { bitmap ->
                                Image(bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(icon))
                            }
                        }
                        if (!showLabels) return@Column

                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = Palvera.space.xs),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewFrame(
    modifier: Modifier = Modifier,
    // A lift, not a well: themed plates are a dark tint of the surface and vanished on it.
    fill: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.md, vertical = Palvera.space.sm)
            .clip(MaterialTheme.shapes.medium)
            .background(fill)
            .padding(Palvera.space.md),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}
