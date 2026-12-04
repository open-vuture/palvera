package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperColourStrength
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.solidPreview

@Composable
fun WallpaperStrengthRow(selected: WallpaperColourStrength, onSelect: (WallpaperColourStrength) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_colour_strength)
    NavigationRow(title = title, value = stringResource(selected.labelRes), onClick = { picking = true })

    if (!picking) return
    var draft by rememberSaveable { mutableStateOf(selected) }
    // The same three colours the icons take their accent from, not the picture's swatches.
    val swatches = Palvera.wallpaper.accentSources
    val darkTheme = !Palvera.wallpaper.veilIsLight
    PopoutDialog(
        onDismissRequest = { picking = false },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
                for (strength in WallpaperColourStrength.entries) {
                    val solid = solidPreview(swatches, Palvera.wallpaper.accentFallback, strength.saturationScale, darkTheme)
                    StrengthOption(
                        label = stringResource(strength.labelRes),
                        plate = Color(solid.plate),
                        glyph = Color(solid.symbol),
                        chosen = strength == draft,
                        onClick = { draft = strength },
                    )
                }
            }
        },
        confirmButton = {
            PopoutButton(stringResource(R.string.common_save), {
                onSelect(draft)
                picking = false
            })
        },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), { picking = false }) },
        // A list that wants the height: split beside its title and actions on a phone held sideways.
        splitWhenLow = true,
    )
}

/** One strength: its name and four plates in it. Chosen: lifted one step, its name in the accent. */
@Composable
private fun StrengthOption(label: String, plate: Color, glyph: Color, chosen: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = OPTION_HEIGHT)
            .clip(MaterialTheme.shapes.small)
            .background(if (chosen) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surface)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Palvera.space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        for (icon in StrengthGlyphs) {
            Box(
                modifier = Modifier.size(PLATE).clip(MaterialTheme.shapes.extraSmall).background(plate),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = glyph, modifier = Modifier.size(GLYPH)) }
        }
    }
}

private val StrengthGlyphs = listOf(Icons.Filled.Home, Icons.Filled.Call, Icons.Filled.Email, Icons.Filled.Place)
private val OPTION_HEIGHT = 52.dp
private val PLATE = 30.dp
private val GLYPH = 18.dp
