package com.openvuture.palvera.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.AppCustomization
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

sealed interface AppAction {
    data object PinToMenu : AppAction
    data object UnpinFromMenu : AppAction
    data object Rename : AppAction
    data object ChangeIcon : AppAction
    data object EditTags : AppAction
    data object Hide : AppAction
    data object Unhide : AppAction
    data object AppInfo : AppAction
    data object Uninstall : AppAction
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppContextMenu(
    label: String,
    icon: android.graphics.Bitmap?,
    customization: AppCustomization?,
    isInMenu: Boolean,
    canUninstall: Boolean,
    onAction: (AppAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = Palvera.space.xl),
        ) {
            Header(label = label, icon = icon, customization = customization)

            HorizontalDivider(
                modifier = Modifier.padding(vertical = Palvera.space.sm),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (isInMenu) {
                MenuRow(Icons.Default.Star, stringResource(R.string.home_app_unpin_from_menu)) {
                    onAction(AppAction.UnpinFromMenu)
                }
            } else {
                MenuRow(Icons.Default.Add, stringResource(R.string.home_app_pin_to_menu)) {
                    onAction(AppAction.PinToMenu)
                }
            }

            MenuRow(Icons.Default.Edit, stringResource(R.string.common_rename)) { onAction(AppAction.Rename) }
            MenuRow(Icons.Default.Face, stringResource(R.string.home_app_change_icon)) { onAction(AppAction.ChangeIcon) }
            MenuRow(Icons.Default.Star, stringResource(R.string.home_app_tags)) { onAction(AppAction.EditTags) }

            if (customization?.hidden == true) {
                MenuRow(Icons.Default.Info, stringResource(R.string.home_app_unhide)) { onAction(AppAction.Unhide) }
            } else {
                MenuRow(Icons.Default.Warning, stringResource(R.string.home_app_hide)) { onAction(AppAction.Hide) }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = Palvera.space.sm),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            MenuRow(Icons.Default.Info, stringResource(R.string.home_app_info)) { onAction(AppAction.AppInfo) }

            if (canUninstall) {
                MenuRow(
                    icon = Icons.Default.Delete,
                    label = stringResource(R.string.home_app_uninstall),
                    tint = MaterialTheme.colorScheme.error,
                ) { onAction(AppAction.Uninstall) }
            }
        }
    }
}

@Composable
private fun Header(label: String, icon: android.graphics.Bitmap?, customization: AppCustomization?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.lg),
    ) {
        if (icon != null) {
            androidx.compose.foundation.Image(
                bitmap = icon.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(GridMetrics.icon),
            )
        }

        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val renamed = stringResource(R.string.home_app_note_renamed)
            val customIcon = stringResource(R.string.home_app_note_custom_icon)
            val hidden = stringResource(R.string.home_app_note_hidden)
            val notes = buildList {
                if (customization?.customLabel != null) add(renamed)
                if (customization?.borrowedIconFrom != null) add(customIcon)
                if (customization?.hidden == true) add(hidden)
                customization?.tags?.takeIf { it.isNotEmpty() }?.let { add(it.joinToString(", ")) }
            }
            if (notes.isNotEmpty()) {
                Text(
                    text = notes.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.lg),
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}
