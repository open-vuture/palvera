package com.openvuture.palvera.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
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
import com.openvuture.palvera.data.GestureAction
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
    DoubleTapDragUp(R.string.gesture_double_tap_drag_up, R.string.gesture_double_tap_drag_vertical_summary),
    DoubleTapDragDown(R.string.gesture_double_tap_drag_down, R.string.gesture_double_tap_drag_vertical_summary),
    DoubleTapDragLeft(R.string.gesture_double_tap_drag_left, R.string.gesture_double_tap_drag_horizontal_summary),
    DoubleTapDragRight(R.string.gesture_double_tap_drag_right, R.string.gesture_double_tap_drag_horizontal_summary),
    CornerTopLeft(R.string.gesture_corner_top_left, R.string.gesture_corner_summary),
    CornerTopRight(R.string.gesture_corner_top_right, R.string.gesture_corner_summary),
    CornerBottomLeft(R.string.gesture_corner_bottom_left, R.string.gesture_corner_summary),
    CornerBottomRight(R.string.gesture_corner_bottom_right, R.string.gesture_corner_summary),
    ButtonDoubleTap(R.string.gesture_button_double_tap, R.string.gesture_button_double_tap_summary),
    ButtonTripleTap(R.string.gesture_button_triple_tap, R.string.gesture_button_triple_tap_summary),
    ButtonHold(R.string.gesture_button_hold, R.string.gesture_button_hold_summary),
    ButtonSwipeVertical(R.string.gesture_button_swipe_vertical, R.string.gesture_button_swipe_vertical_summary),
    ButtonSwipeHorizontal(R.string.gesture_button_swipe_horizontal, R.string.gesture_button_swipe_horizontal_summary),
}

private val ReassignableGesture.carriesSliders: Boolean
    get() = holdDragPartner != null

/** The other end of a double tap and drag's axis, which a slider bound to this end also takes. */
internal val ReassignableGesture.holdDragPartner: ReassignableGesture?
    get() = when (this) {
        ReassignableGesture.DoubleTapDragUp -> ReassignableGesture.DoubleTapDragDown
        ReassignableGesture.DoubleTapDragDown -> ReassignableGesture.DoubleTapDragUp
        ReassignableGesture.DoubleTapDragLeft -> ReassignableGesture.DoubleTapDragRight
        ReassignableGesture.DoubleTapDragRight -> ReassignableGesture.DoubleTapDragLeft
        else -> null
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
        items(GestureSection.entries) { section ->
            SettingsGroup(title = stringResource(section.titleRes)) {
                for (gesture in section.gestures) {
                    NavigationRow(
                        title = stringResource(gesture.titleRes),
                        trailing = { BoundMarkAndChevron(context.settings.gestures.bindingFor(gesture).isBound) },
                        onClick = { editing = gesture },
                    )
                }
            }
        }
    }

    editing?.let { gesture ->
        ActionPopout(
            title = stringResource(gesture.titleRes),
            binding = context.settings.gestures.bindingFor(gesture),
            apps = ActionApps(context.apps, context.labelForKey, appearanceKey),
            options = if (gesture.carriesSliders) availableActions else plainActions,
            explanation = buildList {
                add(stringResource(gesture.subtitleRes))
                // The camera's double tap also runs from the island, over any app.
                if (gesture != ReassignableGesture.CutoutTap) add(stringResource(R.string.gesture_home_screen_only))
            },
            onSave = { binding ->
                editing = null
                context.assign(gesture, binding)
                // Stored anyway: the gesture works as soon as the service is switched on.
                if (binding.action == GestureAction.LockScreen && !context.island.isServiceEnabled) {
                    context.island.onOpenServiceSettings()
                }
            },
            onDismiss = { editing = null },
        )
    }
}

internal enum class GestureSection(@StringRes val titleRes: Int, val gestures: List<ReassignableGesture>) {
    HomeScreen(
        R.string.gesture_section_home,
        listOf(
            ReassignableGesture.SwipeUp, ReassignableGesture.SwipeDown,
            ReassignableGesture.EdgeSwipeLeft, ReassignableGesture.EdgeSwipeRight,
            ReassignableGesture.EdgeDoubleSwipeLeft, ReassignableGesture.EdgeDoubleSwipeRight,
            ReassignableGesture.DoubleTap, ReassignableGesture.TripleTap,
        ),
    ),
    Corners(
        R.string.gesture_section_corners,
        listOf(ReassignableGesture.CornerTopLeft, ReassignableGesture.CornerTopRight, ReassignableGesture.CornerBottomLeft, ReassignableGesture.CornerBottomRight),
    ),
    DoubleTapAndDrag(
        R.string.gesture_section_drag,
        listOf(ReassignableGesture.DoubleTapDragUp, ReassignableGesture.DoubleTapDragDown, ReassignableGesture.DoubleTapDragLeft, ReassignableGesture.DoubleTapDragRight),
    ),
    Special(
        R.string.gesture_section_special,
        listOf(
            ReassignableGesture.CutoutTap, ReassignableGesture.ButtonDoubleTap, ReassignableGesture.ButtonTripleTap,
            ReassignableGesture.ButtonHold, ReassignableGesture.ButtonSwipeVertical, ReassignableGesture.ButtonSwipeHorizontal,
        ),
    ),
}

/** A bound gesture shows a check, a free one nothing: action names differ too much in length to stand there. */
@Composable
private fun BoundMarkAndChevron(isBound: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
        Box(Modifier.size(BOUND_MARK_SIZE), contentAlignment = Alignment.Center) {
            if (isBound) {
                Icon(Icons.Default.Check, contentDescription = stringResource(R.string.gesture_bound), tint = MaterialTheme.colorScheme.primary)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val BOUND_MARK_SIZE = 24.dp

internal fun GestureSettings.bindingFor(gesture: ReassignableGesture): GestureBinding =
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
        ReassignableGesture.DoubleTapDragUp -> doubleTapDragUp
        ReassignableGesture.DoubleTapDragDown -> doubleTapDragDown
        ReassignableGesture.DoubleTapDragLeft -> doubleTapDragLeft
        ReassignableGesture.DoubleTapDragRight -> doubleTapDragRight
        ReassignableGesture.CornerTopLeft -> cornerTopLeft
        ReassignableGesture.CornerTopRight -> cornerTopRight
        ReassignableGesture.CornerBottomLeft -> cornerBottomLeft
        ReassignableGesture.CornerBottomRight -> cornerBottomRight
    }

private fun SettingsContext.assign(gesture: ReassignableGesture, binding: GestureBinding) {
    onChange { settings -> settings.copy(gestures = settings.gestures.assigned(gesture, binding)) }
}

/** A slider takes both ends of its axis; replacing it on one end frees the other. */
internal fun GestureSettings.assigned(gesture: ReassignableGesture, binding: GestureBinding): GestureSettings {
    val partner = gesture.holdDragPartner ?: return with(gesture, binding)
    val replaced = bindingFor(gesture)
    val partnerBinding = when {
        binding.action.isSlider -> binding
        replaced.action.isSlider && bindingFor(partner) == replaced -> GestureBinding()
        else -> return with(gesture, binding)
    }
    return with(gesture, binding).with(partner, partnerBinding)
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
    ReassignableGesture.DoubleTapDragUp -> copy(doubleTapDragUp = binding)
    ReassignableGesture.DoubleTapDragDown -> copy(doubleTapDragDown = binding)
    ReassignableGesture.DoubleTapDragLeft -> copy(doubleTapDragLeft = binding)
    ReassignableGesture.DoubleTapDragRight -> copy(doubleTapDragRight = binding)
    ReassignableGesture.CornerTopLeft -> copy(cornerTopLeft = binding)
    ReassignableGesture.CornerTopRight -> copy(cornerTopRight = binding)
    ReassignableGesture.CornerBottomLeft -> copy(cornerBottomLeft = binding)
    ReassignableGesture.CornerBottomRight -> copy(cornerBottomRight = binding)
}

// Android 8 has no lock action for an accessibility service.
private val availableActions = GestureAction.entries.filter {
    it != GestureAction.LockScreen || android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P
}

private val plainActions = availableActions.filterNot { it.isSlider }
