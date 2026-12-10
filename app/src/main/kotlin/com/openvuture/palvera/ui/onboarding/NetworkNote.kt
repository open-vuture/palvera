package com.openvuture.palvera.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R

/** The onboarding's network card for someone who is past it: shown once, after the update note. */
@Composable
fun NetworkNote(onNotNow: () -> Unit, onOpenSettings: () -> Unit) {
    FirstStartCard(
        title = stringResource(R.string.first_start_network_title),
        paragraphs = paragraphs(R.string.network_note_text, R.string.first_start_network_where),
        actions = CardActions(
            stringResource(R.string.first_start_not_now), onNotNow,
            stringResource(R.string.first_start_open_settings), onOpenSettings,
        ),
    )
}
