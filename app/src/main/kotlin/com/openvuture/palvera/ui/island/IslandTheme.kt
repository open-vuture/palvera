package com.openvuture.palvera.ui.island

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.openvuture.palvera.ui.theme.bestForegroundOn
import com.openvuture.palvera.ui.theme.ensureContrast

/** Black like every phone's island; only the accent comes from the theme, held readable on black. */
@Composable
fun IslandTheme(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val islandScheme = remember(scheme) {
        val accent = Color(ensureContrast(scheme.primary.toArgb(), Color.Black.toArgb(), ACCENT_ON_BLACK))
        scheme.copy(
            surface = Color.Black,
            onSurface = Color.White,
            onSurfaceVariant = MUTED_ON_BLACK,
            outline = TRACK_ON_BLACK,
            primary = accent,
            onPrimary = Color(bestForegroundOn(accent.toArgb())),
        )
    }
    MaterialTheme(colorScheme = islandScheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
}

/** Text level, not the 3:1 for marks: at 3:1 a dark accent's small glyphs read dim on black. */
private const val ACCENT_ON_BLACK = 4.5

/** About 10:1 on black, for the second line of a panel. */
private val MUTED_ON_BLACK = Color(0xFFB4B4B4)

/** The unplayed seek line and a paused dot: just over 3:1 on black, quieter than the text. */
private val TRACK_ON_BLACK = Color(0xFF666666)
