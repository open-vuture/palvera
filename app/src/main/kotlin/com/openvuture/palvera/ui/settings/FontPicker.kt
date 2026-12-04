package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.ClockFont
import com.openvuture.palvera.data.DefaultFonts
import com.openvuture.palvera.data.FontChoice
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.LocalUploadedFonts
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.fontFamilyOf
import com.openvuture.palvera.ui.theme.labelOf

@Composable
fun FontPicker(
    title: String,
    selected: FontChoice,
    onSelect: (FontChoice) -> Unit,
    onUpload: () -> Unit,
    onDeleteFont: (String) -> Unit,
    sample: String = FONT_SAMPLE,
) {
    val uploaded = LocalUploadedFonts.current
    val choices: List<FontChoice> = remember(uploaded) {
        PALVERA_FONTS + ClockFont.entries.map { FontChoice.Builtin(it) }.filterNot { it in PALVERA_FONTS } +
            uploaded.map { FontChoice.Uploaded(it.id) }
    }

    PopoutChoice(
        title = title,
        options = choices,
        selected = selected,
        labelOf = { labelOf(it) },
        onSelect = onSelect,
        split = OptionSplit(
            leadingTitle = stringResource(R.string.app_name),
            leadingCount = PALVERA_FONTS.size,
            restTitle = stringResource(R.string.settings_font_group_more),
        ),
        labelStyleOf = { MaterialTheme.typography.bodyLarge.copy(fontFamily = fontFamilyOf(it)) },
        preview = { font -> FontSpecimen(font, sample) },
        footer = { inHand ->
            var confirmDelete by rememberSaveable { mutableStateOf(false) }
            Column(modifier = Modifier.padding(top = Palvera.space.sm)) {
                FooterAction(SettingsIcons.Upload, stringResource(R.string.settings_font_upload), onUpload)
                // Only an uploaded font can go; the built-in faces are part of Palvera.
                if (inHand is FontChoice.Uploaded && uploaded.any { it.id == inHand.id }) {
                    FooterAction(SettingsIcons.Delete, stringResource(R.string.settings_font_delete), { confirmDelete = true })
                }
            }
            if (confirmDelete && inHand is FontChoice.Uploaded) {
                DeleteFontDialog(
                    name = labelOf(inHand),
                    onConfirm = {
                        confirmDelete = false
                        onDeleteFont(inHand.id)
                    },
                    onDismiss = { confirmDelete = false },
                )
            }
        },
    )
}

@Composable
private fun DeleteFontDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_font_delete_title)) },
        text = { Text(stringResource(R.string.settings_font_delete_text, name)) },
        confirmButton = { PopoutButton(stringResource(R.string.common_delete), onConfirm) },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), onDismiss) },
    )
}

@Composable
private fun FontSpecimen(font: FontChoice, sample: String) {
    val family = fontFamilyOf(font)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = sample,
            style = MaterialTheme.typography.displaySmall,
            fontFamily = family,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.settings_font_pangram),
            style = MaterialTheme.typography.bodyLarge,
            fontFamily = family,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Palvera.space.sm),
        )
    }
}

@Composable
private fun FooterAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(horizontal = Palvera.space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(ACTION_ICON))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** The two faces Palvera is set in by default, on top of every font list. */
private val PALVERA_FONTS: List<FontChoice> = listOf(DefaultFonts.heading, DefaultFonts.text)

/** Letters and figures, judged the same way in every font. */
const val FONT_SAMPLE = "AaBb 1234"
private val ACTION_ICON = 20.dp
