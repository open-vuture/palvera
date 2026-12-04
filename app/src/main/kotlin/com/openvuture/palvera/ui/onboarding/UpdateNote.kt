package com.openvuture.palvera.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R

/** Shown once after an update: the wordmark, the version and a thank-you. */
@Composable
fun UpdateNote(versionName: String, onClose: () -> Unit, onWhatsNew: () -> Unit) {
    FirstStartCard(
        title = stringResource(R.string.update_note_title),
        paragraphs = listOf(
            stringResource(R.string.update_note_version, versionName),
            stringResource(R.string.update_note_thanks),
        ),
        actions = CardActions(
            stringResource(R.string.common_close), onClose,
            stringResource(R.string.update_note_whats_new), onWhatsNew,
        ),
    )
}
