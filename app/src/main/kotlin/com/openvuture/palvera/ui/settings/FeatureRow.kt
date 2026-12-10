package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.theme.Palvera

/** On/Off row with an explaining popout; options go in rows below. Null [onTurnOff]: Close only. */
@Composable
fun FeatureRow(
    title: String,
    explanation: List<String>,
    isOn: Boolean,
    onTurnOn: () -> Unit,
    onTurnOff: (() -> Unit)?,
    badge: String? = null,
    valueWhenOn: String? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }

    NavigationRow(
        title = title,
        value = if (isOn) valueWhenOn ?: stringResource(R.string.common_on) else stringResource(R.string.common_off),
        onClick = { open = true },
        badge = badge,
    )

    if (!open) return
    val close = { open = false }
    val action: (() -> Unit)? = if (isOn) onTurnOff else onTurnOn
    PopoutDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = { Explanation(explanation) },
        confirmButton = {
            if (action != null) {
                val label = stringResource(if (isOn) R.string.common_turn_off else R.string.common_turn_on)
                PopoutButton(label, {
                    close()
                    action()
                })
            }
        },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_close), close) },
    )
}

/** Each sentence on its own, with clear air between them. */
@Composable
fun Explanation(sentences: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.lg)) {
        sentences.forEach { Text(it) }
    }
}
