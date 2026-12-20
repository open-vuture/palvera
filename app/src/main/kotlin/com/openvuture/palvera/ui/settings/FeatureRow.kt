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
import com.openvuture.palvera.ui.components.PopoutSwitchButton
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
    experimental: Boolean = false,
    valueWhenOn: String? = null,
    /** Under the explanation while on: an action that belongs to the feature (find the subject again). */
    actionWhenOn: (@Composable () -> Unit)? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }

    NavigationRow(
        title = title,
        value = if (isOn) valueWhenOn else null,
        onClick = { open = true },
        experimental = experimental,
        trailing = { StateAndChevron(isOn) },
    )

    if (open) FeaturePopout(title, explanation, isOn, onTurnOn, onTurnOff, actionWhenOn, onDismiss = { open = false })
}

/** A feature with a page of its own: off, a tap explains it and turns it on; on, a tap opens the page, which shows its switch. */
@Composable
fun FeaturePageRow(
    title: String,
    explanation: List<String>,
    isOn: Boolean,
    onTurnOn: () -> Unit,
    onOpenPage: () -> Unit,
    experimental: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    NavigationRow(
        title = title,
        onClick = { if (isOn) onOpenPage() else open = true },
        experimental = experimental,
        stateDescription = stringResource(if (isOn) R.string.common_on else R.string.common_off),
    )
    if (open) FeaturePopout(title, explanation, isOn = false, onTurnOn = onTurnOn, onTurnOff = null, onDismiss = { open = false })
}

/** The explanation with Close and Turn on, or Turn off while on; null [onTurnOff]: Close only. */
@Composable
fun FeaturePopout(
    title: String,
    explanation: List<String>,
    isOn: Boolean,
    onTurnOn: () -> Unit,
    onTurnOff: (() -> Unit)?,
    actionWhenOn: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val action: (() -> Unit)? = if (isOn) onTurnOff else onTurnOn
    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.xl)) {
                Explanation(explanation)
                if (isOn) actionWhenOn?.invoke()
            }
        },
        confirmButton = {
            if (action != null) {
                PopoutSwitchButton(isOn, {
                    onDismiss()
                    action()
                })
            }
        },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_close), onDismiss) },
    )
}

/** Each sentence on its own, with clear air between them. */
@Composable
fun Explanation(sentences: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.lg)) {
        sentences.forEach { Text(it) }
    }
}
