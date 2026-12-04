package com.openvuture.palvera.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.GestureBinding
import com.openvuture.palvera.data.GestureSettings
import com.openvuture.palvera.ui.theme.Palvera

/** Long presses and icon drag are not reassignable: they are the only way into editing. */
enum class ReassignableGesture(@StringRes val titleRes: Int, @StringRes val subtitleRes: Int) {
    SwipeUp(R.string.gesture_swipe_up, R.string.gesture_swipe_up_summary),
    SwipeDown(R.string.gesture_swipe_down, R.string.gesture_swipe_down_summary),
    EdgeSwipeLeft(R.string.gesture_edge_left, R.string.gesture_edge_left_summary),
    EdgeSwipeRight(R.string.gesture_edge_right, R.string.gesture_edge_right_summary),
    EdgeDoubleSwipeLeft(R.string.gesture_edge_twice_left, R.string.gesture_edge_twice_left_summary),
    EdgeDoubleSwipeRight(R.string.gesture_edge_twice_right, R.string.gesture_edge_twice_right_summary),
    DoubleTap(R.string.gesture_double_tap, R.string.gesture_double_tap_summary),
    TripleTap(R.string.gesture_triple_tap, R.string.gesture_triple_tap_summary),
    CutoutTap(R.string.gesture_cutout_tap, R.string.gesture_cutout_tap_summary),
    ButtonDoubleTap(R.string.gesture_button_double_tap, R.string.gesture_button_double_tap_summary),
    ButtonTripleTap(R.string.gesture_button_triple_tap, R.string.gesture_button_triple_tap_summary),
    ButtonHold(R.string.gesture_button_hold, R.string.gesture_button_hold_summary),
    ButtonSwipeVertical(R.string.gesture_button_swipe_vertical, R.string.gesture_button_swipe_vertical_summary),
    ButtonSwipeHorizontal(R.string.gesture_button_swipe_horizontal, R.string.gesture_button_swipe_horizontal_summary),
}

@Composable
fun GestureSettingsScreen(
    context: SettingsContext,
    appearanceKey: Any,
    title: String,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf<ReassignableGesture?>(null) }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = Palvera.space.sm,
            bottom = Palvera.space.xxl,
        ),
    ) {
        item { SettingsHero(title, icon = SettingsSection.Gestures.icon) }
        // One card per gesture: in one shared card nine rows of near-identical text ran together.
        items(ReassignableGesture.entries) { gesture ->
            SectionTile(
                title = stringResource(gesture.titleRes),
                value = describeAction(context.settings.gestures.bindingFor(gesture), context.labelForKey),
                icon = gesture.icon,
                onClick = { editing = gesture },
            )
        }
    }

    editing?.let { gesture ->
        ActionPopout(
            title = stringResource(gesture.titleRes),
            binding = context.settings.gestures.bindingFor(gesture),
            apps = ActionApps(context.apps, context.labelForKey, appearanceKey),
            explanation = listOf(stringResource(gesture.subtitleRes)),
            onSave = { binding ->
                editing = null
                context.assign(gesture, binding)
            },
            onDismiss = { editing = null },
        )
    }
}

private val ReassignableGesture.icon
    get() = when (this) {
        ReassignableGesture.SwipeUp -> SettingsIcons.SwipeUp
        ReassignableGesture.SwipeDown -> SettingsIcons.SwipeDown
        ReassignableGesture.EdgeSwipeLeft -> SettingsIcons.EdgeLeft
        ReassignableGesture.EdgeSwipeRight -> SettingsIcons.EdgeRight
        ReassignableGesture.EdgeDoubleSwipeLeft -> SettingsIcons.EdgeTwiceLeft
        ReassignableGesture.EdgeDoubleSwipeRight -> SettingsIcons.EdgeTwiceRight
        ReassignableGesture.DoubleTap -> SettingsIcons.DoubleTap
        ReassignableGesture.TripleTap -> SettingsIcons.TripleTap
        ReassignableGesture.CutoutTap -> SettingsIcons.CameraTap
        ReassignableGesture.ButtonDoubleTap -> SettingsIcons.ButtonDoubleTap
        ReassignableGesture.ButtonTripleTap -> SettingsIcons.ButtonTripleTap
        ReassignableGesture.ButtonHold -> SettingsIcons.ButtonHold
        ReassignableGesture.ButtonSwipeVertical -> SettingsIcons.ButtonSwipeVertical
        ReassignableGesture.ButtonSwipeHorizontal -> SettingsIcons.ButtonSwipeHorizontal
    }

private fun GestureSettings.bindingFor(gesture: ReassignableGesture): GestureBinding =
    when (gesture) {
        ReassignableGesture.SwipeUp -> swipeUp
        ReassignableGesture.SwipeDown -> swipeDown
        ReassignableGesture.EdgeSwipeLeft -> edgeSwipeLeft
        ReassignableGesture.EdgeSwipeRight -> edgeSwipeRight
        ReassignableGesture.EdgeDoubleSwipeLeft -> edgeDoubleSwipeLeft
        ReassignableGesture.EdgeDoubleSwipeRight -> edgeDoubleSwipeRight
        ReassignableGesture.DoubleTap -> doubleTap
        ReassignableGesture.TripleTap -> tripleTap
        ReassignableGesture.CutoutTap -> cutoutTap
        ReassignableGesture.ButtonDoubleTap -> buttonDoubleTap
        ReassignableGesture.ButtonTripleTap -> buttonTripleTap
        ReassignableGesture.ButtonHold -> buttonHold
        ReassignableGesture.ButtonSwipeVertical -> buttonSwipeVertical
        ReassignableGesture.ButtonSwipeHorizontal -> buttonSwipeHorizontal
    }

private fun SettingsContext.assign(gesture: ReassignableGesture, binding: GestureBinding) {
    onChange { settings -> settings.copy(gestures = settings.gestures.with(gesture, binding)) }
}

private fun GestureSettings.with(
    gesture: ReassignableGesture,
    binding: GestureBinding,
): GestureSettings = when (gesture) {
    ReassignableGesture.SwipeUp -> copy(swipeUp = binding)
    ReassignableGesture.SwipeDown -> copy(swipeDown = binding)
    ReassignableGesture.EdgeSwipeLeft -> copy(edgeSwipeLeft = binding)
    ReassignableGesture.EdgeSwipeRight -> copy(edgeSwipeRight = binding)
    ReassignableGesture.EdgeDoubleSwipeLeft -> copy(edgeDoubleSwipeLeft = binding)
    ReassignableGesture.EdgeDoubleSwipeRight -> copy(edgeDoubleSwipeRight = binding)
    ReassignableGesture.DoubleTap -> copy(doubleTap = binding)
    ReassignableGesture.TripleTap -> copy(tripleTap = binding)
    ReassignableGesture.CutoutTap -> copy(cutoutTap = binding)
    ReassignableGesture.ButtonDoubleTap -> copy(buttonDoubleTap = binding)
    ReassignableGesture.ButtonTripleTap -> copy(buttonTripleTap = binding)
    ReassignableGesture.ButtonHold -> copy(buttonHold = binding)
    ReassignableGesture.ButtonSwipeVertical -> copy(buttonSwipeVertical = binding)
    ReassignableGesture.ButtonSwipeHorizontal -> copy(buttonSwipeHorizontal = binding)
}
