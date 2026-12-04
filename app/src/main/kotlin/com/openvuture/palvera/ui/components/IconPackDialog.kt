package com.openvuture.palvera.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.IconPack
import com.openvuture.palvera.ui.theme.OverlayMetrics
import com.openvuture.palvera.ui.theme.Palvera
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background

/** A pack only themes the apps it knows; the others keep their own icon. */
@Composable
fun IconPackDialog(
    packs: List<IconPack>,
    /** A few of the user's apps as each pack draws them, by pack; the key null is their own icons. */
    samples: Map<String?, List<ImageBitmap>>,
    selected: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    // Chosen first, written on Save, like every other popout.
    var inHand by rememberSaveable(selected) { mutableStateOf(selected) }
    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_icon_pack)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = OverlayMetrics.maxListHeight)
                    .verticalScroll(rememberScrollState()),
            ) {
                PackRow(
                    label = stringResource(R.string.settings_icon_pack_none),
                    samples = samples[null],
                    selected = inHand == null,
                    onClick = { inHand = null },
                )

                packs.forEach { pack ->
                    PackRow(
                        label = pack.label,
                        samples = samples[pack.packageName],
                        selected = inHand == pack.packageName,
                        onClick = { inHand = pack.packageName },
                    )
                }

                if (packs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_icon_pack_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Palvera.space.sm),
                    )
                }
            }
        },
        confirmButton = { PopoutButton(stringResource(R.string.common_save), { onPick(inHand) }) },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), onDismiss) },
        // A list that wants the height: split beside its title and actions on a phone held sideways.
        splitWhenLow = true,
    )
}

/** A pack row previews the user's apps; height fixed up front so nothing jumps. */
@Composable
internal fun PackRow(label: String, samples: List<ImageBitmap>?, selected: Boolean, onClick: () -> Unit) {
    // Only the chosen option stands on a lift; an accent fill swallowed accent icons.
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Palvera.space.xs / 2)
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) colors.surfaceContainerHighest else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.md),
        verticalArrangement = Arrangement.spacedBy(Palvera.space.sm),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.height(SAMPLE_SIZE),
            horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
        ) {
            samples?.forEach { icon ->
                Image(icon, contentDescription = null, modifier = Modifier.size(SAMPLE_SIZE))
            }
        }
    }
}

/** Large enough to tell one pack's style from another's. */
private val SAMPLE_SIZE = 36.dp
