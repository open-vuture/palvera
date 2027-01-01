package com.openvuture.palvera.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.settings.SettingsIcons

/** Shown once after an update: the wordmark, the version and the way to what changed. */
@Composable
fun UpdateNote(versionName: String, onClose: () -> Unit, onWhatsNew: () -> Unit) {
    FirstStartCard(
        title = stringResource(R.string.update_note_title),
        paragraphs = listOf(
            stringResource(R.string.update_note_version, versionName),
            stringResource(R.string.update_note_thanks),
        ),
        actions = CardActions(
            secondaryLabel = null, onSecondary = {},
            mainLabel = stringResource(R.string.update_note_whats_new), onMain = onWhatsNew,
            mainIcon = SettingsIcons.Changelog,
        ),
        onClose = onClose,
    )
}

/** Right after the update note: why Palvera asks for support, and the chat; it can be closed after a few seconds. */
@Composable
fun SupportNote(onClose: () -> Unit, onSupport: () -> Unit, onShop: () -> Unit, onChat: () -> Unit) {
    FirstStartCard(
        title = stringResource(R.string.support_note_title),
        paragraphs = paragraphs(R.string.support_note_free, R.string.support_note_chat),
        actions = CardActions(
            stringResource(R.string.support_note_shop), onShop,
            stringResource(R.string.support_note_support), onSupport,
            secondaryIcon = SettingsIcons.Shop,
            mainIcon = SettingsIcons.Coffee,
            lead = LeadAction(
                label = stringResource(R.string.common_join_chat),
                shortLabel = stringResource(R.string.support_note_open_chat),
                icon = SettingsIcons.Chat,
                onClick = onChat,
            ),
        ),
        onClose = onClose,
        closeLockedSeconds = SUPPORT_CLOSE_LOCK_SECONDS,
    )
}

private const val SUPPORT_CLOSE_LOCK_SECONDS = 10
