package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.ui.theme.contrastRatio
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.Palvera

/** Name and wallpaper dots left, large accent icon right, both centred on the plate. */
@Composable
fun SettingsHero(title: String, logo: Boolean = false, badge: String? = null, icon: ImageVector? = null) {
    val ink = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.lg)
            .padding(top = Palvera.space.md, bottom = Palvera.space.sm)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .heightIn(min = HERO_HEIGHT)
            .padding(Palvera.space.xl),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.lg),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Palvera.space.md),
        ) {
            WallpaperDots()
            if (logo) {
                // The blossom's eye in the accent, drawn on the same canvas over the logo.
                Box(modifier = Modifier.fillMaxWidth(LOGO_WIDTH_FRACTION)) {
                    Image(
                        painter = painterResource(R.drawable.palvera_logo),
                        contentDescription = title,
                        colorFilter = ColorFilter.tint(ink),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Image(
                        painter = painterResource(R.drawable.palvera_logo_eye),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.matchParentSize(),
                    )
                }
            } else {
                if (badge != null) SettingsBadge(badge)
                Text(text = title, style = MaterialTheme.typography.displaySmall, color = ink)
            }
        }
        if (icon != null && !logo) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(MARK_SIZE),
            )
        }
    }
}

/** A colour that would vanish into the plate is left out, never same-on-same. */
@Composable
private fun WallpaperDots() {
    val plate = MaterialTheme.colorScheme.surfaceContainerHigh
    val colours = Palvera.wallpaper.swatches
        .filter { contrastRatio(it.copy(alpha = 1f).toArgb(), plate.copy(alpha = 1f).toArgb()) >= DOT_MIN_CONTRAST }
        .distinct()
        .take(MAX_DOTS)
    if (colours.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(DOT_GAP)) {
        colours.forEach { Box(Modifier.size(DOT_SIZE).clip(CircleShape).background(it)) }
    }
}

/** Marks what is not finished yet, on a page head and on a row alike. */
@Composable
internal fun SettingsBadge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Palvera.space.sm, vertical = Palvera.space.xs),
    )
}

/** The logo's share of the page width: large, with air on the right like a title has. */
private const val LOGO_WIDTH_FRACTION = 0.85f

/** Tall enough to read as the page's head rather than one more tile. */
private val HERO_HEIGHT = 120.dp

/** The section mark fills the plate's height inside its padding: 120dp less 24dp above and below. */
private val MARK_SIZE = 72.dp

private val DOT_SIZE = 12.dp
private val DOT_GAP = 6.dp
private const val MAX_DOTS = 5

/** Enough for a dot to read as a colour on the plate rather than a gap in it. */
private const val DOT_MIN_CONTRAST = 1.4
