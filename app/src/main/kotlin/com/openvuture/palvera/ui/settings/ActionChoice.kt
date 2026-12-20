package com.openvuture.palvera.ui.settings

import androidx.annotation.StringRes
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
import com.openvuture.palvera.ui.home.TIMER_MINUTES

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
    // Sliders only work where a finger drags: widgets and other gestures leave them out.
    options: List<GestureAction> = GestureAction.entries.filterNot {
        it.isSlider || (it == GestureAction.LockScreen && android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.P)
    },
) {
    var pickingApp by rememberSaveable { mutableStateOf(false) }
    var pickingMinutes by rememberSaveable { mutableStateOf(false) }

    if (pickingMinutes) {
        val current = binding.timerMinutes.takeIf { binding.action == GestureAction.StartTimer }
        ChoicePopout(
            title = stringResource(R.string.gesture_timer_length),
            options = (TIMER_MINUTES + listOfNotNull(current)).distinct().sorted(),
            selected = current ?: DEFAULT_TIMER_MINUTES,
            labelOf = { stringResource(R.string.widget_timer_minutes, it) },
            onSave = { minutes -> onSave(GestureBinding(GestureAction.StartTimer, timerMinutes = minutes)) },
            // Cancel steps back to the actions, as the app picker does.
            onDismiss = { pickingMinutes = false },
        )
        return
    }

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

    // Grouped by what they work on; Nothing stands alone on top.
    val sorted = options.sortedBy { it.area.ordinal }
    val sectionTitles = buildMap {
        sorted.forEachIndexed { index, action ->
            val area = action.area
            if (area.titleRes != null && (index == 0 || sorted[index - 1].area != area)) put(index, stringResource(area.titleRes))
        }
    }
    ChoicePopout(
        title = title,
        options = sorted,
        selected = binding.action,
        split = OptionSplit(sectionTitles),
        labelOf = { stringResource(it.labelRes) },
        explanation = explanation,
        onSave = { action ->
            when (action) {
                GestureAction.OpenApp -> pickingApp = true
                GestureAction.StartTimer -> pickingMinutes = true
                else -> onSave(GestureBinding(action))
            }
        },
        onDismiss = onDismiss,
    )
}

private enum class ActionArea(@StringRes val titleRes: Int?) {
    Nothing(null),
    Palvera(R.string.gesture_area_palvera),
    Phone(R.string.gesture_area_phone),
    Music(R.string.gesture_area_music),
    Clock(R.string.gesture_area_clock),
    Apps(R.string.gesture_area_apps),
}

private val GestureAction.area: ActionArea
    get() = when (this) {
        GestureAction.None -> ActionArea.Nothing
        GestureAction.OpenAppList, GestureAction.OpenSearch, GestureAction.OpenSettings, GestureAction.EditMode, GestureAction.RandomWallpaper,
        -> ActionArea.Palvera
        GestureAction.ToggleTorch, GestureAction.TorchStrength, GestureAction.Volume, GestureAction.ToggleRinger, GestureAction.LockScreen -> ActionArea.Phone
        GestureAction.PlayPause, GestureAction.NextTrack, GestureAction.PreviousTrack -> ActionArea.Music
        GestureAction.OpenAlarms, GestureAction.OpenTimers, GestureAction.StartTimer -> ActionArea.Clock
        GestureAction.OpenApp -> ActionArea.Apps
    }

/** What a row says a binding does. An `OpenApp` binding names the app, not the action. */
@Composable
fun describeAction(binding: GestureBinding, labelForKey: (String) -> String): String {
    if (!binding.isComplete) return stringResource(GestureAction.None.labelRes)
    if (binding.action == GestureAction.StartTimer) {
        return stringResource(R.string.gesture_start_timer_named, binding.timerMinutes ?: 0)
    }
    if (binding.action != GestureAction.OpenApp) return stringResource(binding.action.labelRes)

    val name = binding.appKey?.let(labelForKey).orEmpty()
    return if (name.isEmpty()) stringResource(R.string.gesture_open_missing_app) else stringResource(R.string.gesture_open_named_app, name)
}

private const val DEFAULT_TIMER_MINUTES = 5
