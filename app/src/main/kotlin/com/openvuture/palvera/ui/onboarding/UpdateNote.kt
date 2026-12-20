package com.openvuture.palvera.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.settings.SettingsIcons

/** Shown once after an update: the wordmark, the version, a thank-you and the GitHub page. */
@Composable
fun UpdateNote(versionName: String, onClose: () -> Unit, onWhatsNew: () -> Unit, onGithub: () -> Unit) {
    FirstStartCard(
        title = stringResource(R.string.update_note_title),
        paragraphs = listOf(
            stringResource(R.string.update_note_version, versionName),
            stringResource(R.string.update_note_thanks),
            stringResource(R.string.update_note_star_ask),
        ),
        actions = CardActions(
            stringResource(R.string.update_note_github), onGithub,
            stringResource(R.string.update_note_whats_new), onWhatsNew,
            secondaryIcon = SettingsIcons.Github,
            mainIcon = SettingsIcons.Changelog,
        ),
        onClose = onClose,
    )
}

/** Right after the update note: why Palvera asks for support; it can be closed after a few seconds. */
@Composable
fun SupportNote(onClose: () -> Unit, onSupport: () -> Unit, onShop: () -> Unit) {
    FirstStartCard(
        title = stringResource(R.string.support_note_title),
        paragraphs = paragraphs(R.string.support_note_free, R.string.support_note_only_with_you, R.string.support_note_why),
        actions = CardActions(
            stringResource(R.string.support_note_shop), onShop,
            stringResource(R.string.support_note_support), onSupport,
            secondaryIcon = SettingsIcons.Shop,
            mainIcon = SettingsIcons.Coffee,
        ),
        onClose = onClose,
        closeLockedSeconds = SUPPORT_CLOSE_LOCK_SECONDS,
    )
}

private const val SUPPORT_CLOSE_LOCK_SECONDS = 10
