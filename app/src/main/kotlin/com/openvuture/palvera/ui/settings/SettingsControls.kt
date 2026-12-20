package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.components.BlockSwitch
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera
import androidx.compose.ui.unit.sp

/** Shared settings rows: name left, value right, nothing under the name. */

/** Navigates to a screen or popout; value shows the current setting before the chevron. */
@Composable
fun NavigationRow(
    title: String,
    value: String? = null,
    /** What stands at the row's end: the chevron, the state and chevron, or the sign of what a tap does (Find again). */
    trailing: @Composable () -> Unit = { RowChevron() },
    /** Null while the row only reports (a search running). */
    onClick: (() -> Unit)?,
    experimental: Boolean = false,
    /** Read out where the row shows no value or switch, but a tap depends on the state. */
    stateDescription: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (stateDescription != null) Modifier.semantics { this.stateDescription = stateDescription } else Modifier)
            .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        RowTitleAndValue(
            title = title,
            value = value,
            titleStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = ROW_TEXT),
            modifier = Modifier.weight(1f),
            experimental = experimental,
        )
        trailing()
    }
}

/** An on/off state at a row that opens its own popout or page: the switch shows it, the card does the tapping. */
@Composable
fun StateAndChevron(isOn: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
        BlockSwitch(checked = isOn, onCheckedChange = null)
        RowChevron()
    }
}

@Composable
fun RowChevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.lg),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = ROW_TEXT), modifier = Modifier.weight(1f))
        BlockSwitch(checked = checked, onCheckedChange = null, announceState = false)
    }
}

/** Stepper for values where the exact number matters, not a position on a scale. */
@Composable
fun StepperRow(
    title: String,
    value: Int,
    range: IntRange,
    step: Int,
    valueLabel: @Composable (Int) -> String,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Palvera.space.md, vertical = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )

        StepButton(
            symbol = "\u2212",
            description = stringResource(R.string.settings_stepper_less, title),
            enabled = value > range.first,
            onClick = { onChange((value - step).coerceIn(range)) },
        )

        Text(
            text = valueLabel(value),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(STEPPER_VALUE_WIDTH),
        )

        StepButton(
            symbol = "+",
            description = stringResource(R.string.settings_stepper_more, title),
            enabled = value < range.last,
            onClick = { onChange((value + step).coerceIn(range)) },
        )
    }
}

/** Plain sign, not an icon: core Material has no minus, mixed glyphs look unrelated. */
@Composable
private fun StepButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val content = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    }

    Box(
        modifier = Modifier
            .size(GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = symbol, style = MaterialTheme.typography.bodyLarge, color = content)
    }
}

/** Wide enough for `-160 dp`, so the buttons do not move as the number changes. */
private val STEPPER_VALUE_WIDTH = 72.dp

private const val DISABLED_ALPHA = 0.38f

/** A setting's tile: a touch target and a little air, so one tile reads as one setting. */
internal val ROW_HEIGHT = 60.dp

/** A setting's name: a step above body text, so a tile reads at arm's length. */
internal val ROW_TEXT = 17.sp

/** A value never takes more than this of a row, so a long font name cannot push the title out. */
