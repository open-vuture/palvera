package com.openvuture.palvera.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog
import com.openvuture.palvera.ui.components.LoadingIndicator
import com.openvuture.palvera.ui.TransferWork

fun LazyListScope.palveraSection(context: SettingsContext) {
    val about = context.about

    item {
        SettingsGroup(title = stringResource(R.string.about_version), icon = SettingsIcons.Info) {
            val version = if (about.releaseName.isBlank()) {
                about.version
            } else {
                stringResource(R.string.about_version_named, about.version, about.releaseName)
            }
            // The same row as every other, without chevron and tap: it only reports.
            NavigationRow(stringResource(R.string.app_name), value = version, trailing = {}, onClick = null)
            about.newerVersion?.let { newer ->
                NavigationRow(stringResource(R.string.about_update_available), value = newer, onClick = about.onShowUpdate)
            }
            if (about.hasUpdateCheck) FeatureRow(
                title = stringResource(R.string.about_update_check),
                explanation = listOf(
                    stringResource(R.string.about_update_check_explain_what),
                    stringResource(R.string.about_update_check_explain_privacy),
                ),
                isOn = about.isUpdateCheckOn,
                onTurnOn = { about.onUpdateCheck(true) },
                onTurnOff = { about.onUpdateCheck(false) },
            )
            NavigationRow(stringResource(R.string.onboarding_start_again), onClick = about.onStartOnboarding)
        }
    }

    item {
        SettingsGroup(title = stringResource(R.string.about_your_settings), icon = SettingsIcons.Tune) {
            val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { uri ->
                uri?.let(about.onExport)
            }
            // Any type: a file shared through a messenger often arrives as octet-stream.
            val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                uri?.let(about.onImport)
            }
            var confirmReset by rememberSaveable { mutableStateOf(false) }

            // While a file is written or read, its row turns the blossom and no row starts another.
            val idle = about.running == null
            TransferRow(stringResource(R.string.about_export), about.running == TransferWork.Export, idle) { exporter.launch(BACKUP_NAME) }
            TransferRow(stringResource(R.string.about_import), about.running == TransferWork.Import, idle) { importer.launch(arrayOf("*/*")) }
            TransferRow(stringResource(R.string.about_reset), about.running == TransferWork.Reset, idle) { confirmReset = true }

            if (confirmReset) {
                ResetDialog(
                    onConfirm = {
                        confirmReset = false
                        about.onReset()
                    },
                    onDismiss = { confirmReset = false },
                )
            }
        }
    }

    item {
        SettingsGroup(title = stringResource(R.string.about_support), icon = SettingsIcons.Heart) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(Palvera.space.lg),
                verticalArrangement = Arrangement.spacedBy(Palvera.space.lg),
            ) {
                // The mark beside the three lines it signs; the action under both, full width.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Palvera.space.lg),
                ) {
                    Image(
                        painter = painterResource(R.drawable.openvuture_mark),
                        // A brand name, the same in every language; the mark opens its site.
                        contentDescription = "OpenVuture",
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .width(MARK_WIDTH)
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClick = about.onOpenWebsite),
                    )
                    Text(
                        text = stringResource(R.string.about_made_by),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                // Two equal ways to help, side by side as two halves of the card's width.
                Row(horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
                    SupportButton(stringResource(R.string.about_donate), about.onDonate, Modifier.weight(1f))
                    SupportButton(stringResource(R.string.about_website), about.onOpenWebsite, Modifier.weight(1f))
                }
            }
            NavigationRow(
                title = stringResource(R.string.common_join_chat),
                value = stringResource(R.string.about_chat_host),
                onClick = about.onOpenChat,
            )
        }
    }

    item {
        SettingsGroup(title = stringResource(R.string.about_open_source), icon = SettingsIcons.Github) {
            NavigationRow(
                title = stringResource(R.string.about_license),
                value = stringResource(R.string.about_license_name),
                onClick = about.onOpenLicense,
            )
            NavigationRow(
                title = stringResource(R.string.about_source_code),
                value = stringResource(R.string.about_source_code_host),
                onClick = about.onOpenSourceCode,
            )
            Text(
                text = stringResource(R.string.about_copyright),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(Palvera.space.lg),
            )
        }
    }
}

@Composable
private fun TransferRow(title: String, isRunning: Boolean, isIdle: Boolean, onClick: () -> Unit) {
    if (isRunning) {
        NavigationRow(title, trailing = { LoadingIndicator(size = Palvera.space.lg) }, onClick = null)
    } else {
        NavigationRow(title, onClick = onClick.takeIf { isIdle })
    }
}

@Composable
private fun SupportButton(label: String, onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.heightIn(min = GridMetrics.controlHeight),
    ) { Text(label) }
}

@Composable
private fun ResetDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.about_reset_title)) },
        text = {
            Text(stringResource(R.string.about_reset_text))
        },
        confirmButton = { PopoutButton(stringResource(R.string.about_reset_confirm), onConfirm) },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), onDismiss) },
    )
}

class AboutSetup(
    val version: String,
    /** The flower name of this minor step, such as "Azalea", or blank when it has none. */
    val releaseName: String,
    val running: TransferWork?,
    val onExport: (Uri) -> Unit,
    val onImport: (Uri) -> Unit,
    val onReset: () -> Unit,
    val onDonate: () -> Unit,
    val onOpenWebsite: () -> Unit,
    val onOpenChat: () -> Unit,
    val onOpenLicense: () -> Unit,
    val onOpenSourceCode: () -> Unit,
    val onStartOnboarding: () -> Unit,
    /** False where a store brings the updates. */
    val hasUpdateCheck: Boolean,
    val isUpdateCheckOn: Boolean,
    val onUpdateCheck: (Boolean) -> Unit,
    /** Newer than the installed version, or null; its row opens the update card. */
    val newerVersion: String?,
    val onShowUpdate: () -> Unit,
)

/** A ZIP since format version 2: the settings with every wallpaper and font (see docs/settings-backup.md). */
private const val BACKUP_TYPE = "application/zip"
private const val BACKUP_NAME = "palvera-backup.zip"
private val MARK_WIDTH = 64.dp
