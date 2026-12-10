package com.openvuture.palvera.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.settings.SettingsIcons

/** Shown once after an update: the wordmark, the version and a thank-you. */
@Composable
fun UpdateNote(versionName: String, onClose: () -> Unit, onWhatsNew: () -> Unit, onSupport: () -> Unit) {
    FirstStartCard(
        title = stringResource(R.string.update_note_title),
        paragraphs = listOf(
            stringResource(R.string.update_note_version, versionName),
            stringResource(R.string.update_note_thanks),
            stringResource(R.string.update_note_support_ask),
        ),
        actions = CardActions(
            stringResource(R.string.update_note_support), onSupport,
            stringResource(R.string.update_note_whats_new), onWhatsNew,
            secondaryIcon = SettingsIcons.Coffee,
            mainIcon = SettingsIcons.Changelog,
        ),
        onClose = onClose,
    )
}
