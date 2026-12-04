package com.openvuture.palvera.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.GestureAction
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.ui.components.AppPickerDialog

class ActionApps(
    val apps: List<SearchResult.App>,
    val labelForKey: (String) -> String,
    val appearanceKey: Any,
)

/** One flow for gestures and the widget editor; "Nothing" is an action, so no separate Clear. */
@Composable
fun ActionPopout(
    title: String,
    binding: GestureBinding,
    apps: ActionApps,
    onSave: (GestureBinding) -> Unit,
    onDismiss: () -> Unit,
    explanation: List<String> = emptyList(),
) {
    var pickingApp by rememberSaveable { mutableStateOf(false) }

    if (pickingApp) {
        AppPickerDialog(
            title = stringResource(R.string.gesture_pick_app, title.replaceFirstChar { it.lowercase() }),
            apps = apps.apps,
            appearanceKey = apps.appearanceKey,
            onPick = { key -> onSave(GestureBinding(GestureAction.OpenApp, key)) },
            // Cancel steps back to the actions, not out of the whole choice.
            onDismiss = { pickingApp = false },
            selectedKey = binding.appKey.takeIf { binding.action == GestureAction.OpenApp },
        )
        return
    }

    ChoicePopout(
        title = title,
        options = GestureAction.entries,
        selected = binding.action,
        labelOf = { stringResource(it.labelRes) },
        explanation = explanation,
        onSave = { action ->
            if (action == GestureAction.OpenApp) pickingApp = true else onSave(GestureBinding(action))
        },
        onDismiss = onDismiss,
    )
}

/** What a row says a binding does. An `OpenApp` binding names the app, not the action. */
@Composable
fun describeAction(binding: GestureBinding, labelForKey: (String) -> String): String {
    if (!binding.isComplete) return stringResource(GestureAction.None.labelRes)
    if (binding.action != GestureAction.OpenApp) return stringResource(binding.action.labelRes)

    val name = binding.appKey?.let(labelForKey).orEmpty()
    return if (name.isEmpty()) stringResource(R.string.gesture_open_missing_app) else stringResource(R.string.gesture_open_named_app, name)
}
