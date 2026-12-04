package com.openvuture.palvera.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.openvuture.palvera.ui.theme.ContrastRequirement
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.bestForegroundOn
import com.openvuture.palvera.ui.theme.ensureContrast

/** Edit marks held to 3:1 against the wallpaper on an opposite halo; the bare accent vanished. */
@Immutable
internal data class EditMarks(val tint: Color, val line: Color, val halo: Color)

@Composable
internal fun rememberEditMarks(): EditMarks {
    val behind = Palvera.wallpaper.behindFreeText.toArgb()
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    return remember(behind, accent) {
        val line = ensureContrast(accent, behind, ContrastRequirement.NON_TEXT)
        val halo = bestForegroundOn(line)
        EditMarks(
            // The opposite end of the scale, not the accent: a red tint on a red wallpaper is no tint.
            tint = Color(bestForegroundOn(behind)).copy(alpha = EDIT_TINT_ALPHA),
            line = Color(line),
            halo = Color(halo),
        )
    }
}

/** How strongly a widget is veiled while editing, so the layer over it reads as movable. */
private const val EDIT_TINT_ALPHA = 0.22f
