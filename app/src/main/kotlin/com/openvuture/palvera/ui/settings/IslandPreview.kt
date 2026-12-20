package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.data.IslandSettings
import com.openvuture.palvera.ui.island.AlarmGlyph
import com.openvuture.palvera.ui.island.ChargingGlyph
import com.openvuture.palvera.ui.island.IslandTheme
import com.openvuture.palvera.ui.island.MediaGlyph
import com.openvuture.palvera.ui.island.NotificationGlyph
import com.openvuture.palvera.ui.theme.IslandMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** A drawing of the capsule at real size, since a shaped setting is shown, not described. */
@Composable
fun IslandPreview(island: IslandSettings, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.md, vertical = Palvera.space.sm)
            .height(PREVIEW_HEIGHT)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCREEN_ALPHA)),
    ) {
        // Stand-in status bar: the island sits beside the system row, not over it.
        Row(
            Modifier
                .fillMaxWidth()
                .height(FAKE_STATUS_BAR)
                .padding(horizontal = Palvera.space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "9:41",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = SYSTEM_ALPHA),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "▲ ▮",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = SYSTEM_ALPHA),
            )
        }

        IslandTheme { Capsule(island, Modifier.align(Alignment.TopCenter)) }
    }
}

@Composable
private fun Capsule(island: IslandSettings, modifier: Modifier = Modifier) {
    val corner = CAPSULE_HEIGHT / 2

    Row(
        modifier
            .height(CAPSULE_HEIGHT)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(corner))
            .padding(horizontal = Palvera.space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
    ) {
        val accent = MaterialTheme.colorScheme.primary

        // One glyph per enabled source, flanking the camera, so the switches visibly change the drawing.
        if (island.showMedia) MediaGlyph(accent, IslandMetrics.glyph)
        if (island.showCharging) ChargingGlyph(accent, IslandMetrics.glyph)

        Box(
            Modifier
                .size(FAKE_CUTOUT)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.scrim),
        )

        if (island.showAlarms) AlarmGlyph(accent, IslandMetrics.glyph)
        if (island.showNotifications) NotificationGlyph(accent, IslandMetrics.glyph)
    }
}

/** Stand-ins for system geometry, deliberately not IslandMetrics tokens; capsule height is derived. */
private val PREVIEW_HEIGHT = 96.dp

private val FAKE_STATUS_BAR = 28.dp

private val FAKE_CUTOUT = 20.dp

private val CAPSULE_HEIGHT = IslandMetrics.collapsedHeight

private const val SCREEN_ALPHA = 0.55f
private const val SYSTEM_ALPHA = 0.7f
