package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.ui.theme.Palvera
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.sp

/** Rows live in `SettingsControls.kt` and always sit in a group, which draws their tiles. */

/** Every child of [content] gets its own tile, so a row never draws one. */
@Composable
fun SettingsGroup(
    title: String? = null,
    @Suppress("UNUSED_PARAMETER") icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.lg)
            .padding(top = if (title == null) Palvera.space.sm else GROUP_GAP, bottom = Palvera.space.xs),
    ) {
        if (title != null) GroupHeading(title, action)
        TileColumn(content)
    }
}

/** A group's name in the heading face, in the veil's free-text ink, close to its tiles. */
@Composable
private fun GroupHeading(title: String, action: (@Composable () -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = Palvera.space.sm + Palvera.space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Palvera.wallpaper.onVeil,
            modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

/** A child measuring zero high gets neither tile nor gap. */
@Composable
private fun TileColumn(content: @Composable () -> Unit) {
    val tile = MaterialTheme.colorScheme.surfaceContainerHigh
    val bounds = remember { mutableStateOf(emptyList<IntRect>()) }
    val radius = with(LocalDensity.current) { TILE_RADIUS.toPx() }
    Layout(
        content = content,
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                for (rect in bounds.value) {
                    drawRoundRect(
                        color = tile,
                        topLeft = Offset(rect.left.toFloat(), rect.top.toFloat()),
                        size = Size(rect.width.toFloat(), rect.height.toFloat()),
                        cornerRadius = CornerRadius(radius),
                    )
                }
            },
    ) { measurables, constraints ->
        val gap = TILE_GAP.roundToPx()
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = width, minHeight = 0)) }
        val shown = placeables.filter { it.height > 0 }
        val height = shown.sumOf { it.height } + gap * (shown.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            val rects = ArrayList<IntRect>(shown.size)
            for (placeable in shown) {
                placeable.place(0, y)
                rects += IntRect(0, y, width, y + placeable.height)
                y += placeable.height + gap
            }
            bounds.value = rects
        }
    }
}

/** Full width, one per card: two per row read as a button grid. */
@Composable
fun SectionTile(
    title: String,
    value: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    experimental: Boolean = false,
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.lg, vertical = TILE_GAP / 2),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ROOT_TILE_HEIGHT)
                .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
        ) {
            SectionIcon(icon)
            RowTitleAndValue(
                title = title,
                value = value,
                titleStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = ROOT_TILE_TEXT),
                modifier = Modifier.weight(1f),
                experimental = experimental,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A section's icon: line art in the row's muted ink; the accent is kept for what is chosen or on. */
@Composable
private fun SectionIcon(icon: ImageVector, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(SECTION_ICON),
    )
}

private val SECTION_ICON = 24.dp

/** Between two tiles of one group: enough to see two settings, little enough to see one group. */
internal val TILE_GAP = 4.dp

/** Above a group's heading: the heading sits far from the group before and close to its own. */
private val GROUP_GAP = 32.dp

internal val TILE_RADIUS = 4.dp

/** A section of the root menu: a full thumb's tile, its name larger than a setting's. */
private val ROOT_TILE_HEIGHT = 68.dp
private val ROOT_TILE_TEXT = 19.sp
