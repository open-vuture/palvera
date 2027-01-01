package com.openvuture.palvera.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.Palvera

/** One text field in a dialog; [onConfirm] gets null when cleared, which undoes a rename. */
@Composable
fun TextInputDialog(
    title: String,
    initialValue: String,
    label: String,
    supportingText: String? = null,
    confirmLabel: String = stringResource(R.string.common_save),
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(initialValue) { mutableStateOf(initialValue) }
    val focusRequester = remember { FocusRequester() }

    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(label) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
                // Inside the dialog's own composition: outside, it can run before the field exists and crash.
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                supportingText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Palvera.space.sm),
                    )
                }
            }
        },
        confirmButton = {
            PopoutButton(confirmLabel, { onConfirm(value.trim().ifEmpty { null }) })
        },
        dismissButton = {
            PopoutSecondaryButton(stringResource(R.string.common_cancel), onDismiss)
        },
    )
}
