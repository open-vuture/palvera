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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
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

/** Always three dots: a colour too close to the plate is pushed away from it, never dropped (same-on-same). */
@Composable
private fun WallpaperDots() {
    val plate = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
    val swatches = Palvera.wallpaper.swatches.map { it.copy(alpha = 1f) }.distinct()
    if (swatches.isEmpty()) return
    val colours = mutableListOf<Color>()
    for (index in 0 until DOT_COUNT) {
        val swatch = swatches[index % swatches.size]
        var dot = awayFromPlate(swatch, plate, index / swatches.size)
        // White on a dark plate cannot mix further towards white: a repeat goes the other way instead.
        if (dot in colours) dot = lerp(swatch, if (plate.luminance() > 0.5f) Color.White else Color.Black, REPEAT_STEP * (index + 1))
        colours += dot
    }
    Row(horizontalArrangement = Arrangement.spacedBy(DOT_GAP)) {
        colours.forEach { Box(Modifier.size(DOT_SIZE).clip(CircleShape).background(it)) }
    }
}

/** Mixes towards black on a light plate, white on a dark one, until the dot stands out; [round] tells repeats apart. */
private fun awayFromPlate(colour: Color, plate: Color, round: Int): Color {
    val target = if (plate.luminance() > 0.5f) Color.Black else Color.White
    var mixed = lerp(colour, target, round * REPEAT_STEP)
    var share = round * REPEAT_STEP
    while (contrastRatio(mixed.toArgb(), plate.toArgb()) < DOT_MIN_CONTRAST && share < 1f) {
        share += CONTRAST_STEP
        mixed = lerp(colour, target, share.coerceAtMost(1f))
    }
    return mixed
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
private const val DOT_COUNT = 3

/** How far a repeated swatch moves on, when the wallpaper gave fewer than three. */
private const val REPEAT_STEP = 0.35f
private const val CONTRAST_STEP = 0.1f

/** Enough for a dot to read as a colour on the plate rather than a gap in it. */
private const val DOT_MIN_CONTRAST = 1.4
