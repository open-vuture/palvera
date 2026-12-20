package com.openvuture.palvera.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.Motion

/** Palvera's switch: the 4dp block corners of every other control, never Material's stadium. Null [onCheckedChange]: shows the state only. */
@Composable
fun BlockSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    /** Read out with the switch where no row speaks for it. */
    label: String? = null,
    /** False inside a row that is itself the toggle and already announces the state. */
    announceState: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val track by animateColorAsState(if (checked) colors.primary else colors.surface, Motion.quick(), label = "switch track")
    val thumb by animateColorAsState(if (checked) colors.onPrimary else colors.onSurfaceVariant, Motion.quick(), label = "switch thumb")
    val thumbOffset by animateDpAsState(if (checked) TRACK_WIDTH - THUMB - INSET * 2 else 0.dp, Motion.quick(), label = "switch thumb offset")
    val stateText = stringResource(if (checked) R.string.common_on else R.string.common_off)

    val interactions = remember { MutableInteractionSource() }
    val interaction = when {
        // The drawn block is small; the finger still gets a 48dp target around it.
        onCheckedChange != null -> Modifier
            .minimumInteractiveComponentSize()
            .toggleable(value = checked, interactionSource = interactions, indication = null, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { if (label != null) contentDescription = label }
        announceState -> Modifier.semantics { stateDescription = stateText }
        else -> Modifier
    }

    Box(modifier = modifier.then(interaction), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(TRACK_WIDTH, TRACK_HEIGHT)
                .clip(MaterialTheme.shapes.small)
                .indication(interactions, ripple())
                .background(track)
                .padding(INSET),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                    .size(THUMB)
                    .clip(MaterialTheme.shapes.small)
                    .background(thumb),
            )
        }
    }
}

// About the height of the row text, so the switch sits in the row like a value, not a slab.
private val TRACK_WIDTH = 36.dp
private val TRACK_HEIGHT = 22.dp
private val THUMB = 16.dp
private val INSET = 3.dp
