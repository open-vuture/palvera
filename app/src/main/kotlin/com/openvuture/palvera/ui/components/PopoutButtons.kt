package com.openvuture.palvera.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.menu.MenuIcons
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.SwitchColors

/** The popout's main action: the accent fill. */
@Composable
fun PopoutButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.heightIn(min = GridMetrics.controlHeight),
        contentPadding = buttonPadding(icon),
    ) { ButtonLabel(label, icon) }
}

/** Turn on is always the accent; Turn off always red with a cross, so its meaning shows before it is read. */
@Composable
fun PopoutSwitchButton(isOn: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (!isOn) {
        PopoutButton(stringResource(R.string.common_turn_on), onClick, modifier)
        return
    }
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(containerColor = SwitchColors.turnOff, contentColor = SwitchColors.onTurnOff),
        modifier = modifier.heightIn(min = GridMetrics.controlHeight),
        contentPadding = buttonPadding(MenuIcons.Close),
    ) { ButtonLabel(stringResource(R.string.common_turn_off), MenuIcons.Close) }
}

/** Cancel and every other action that is not the main one: a well, never a bare word. */
@Composable
fun PopoutSecondaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier.heightIn(min = GridMetrics.controlHeight),
        contentPadding = buttonPadding(icon),
    ) { ButtonLabel(label, icon) }
}

/** The one action a card is about: the accent, large; as high as its neighbours on a low screen. */
@Composable
fun PopoutLeadButton(label: String, onClick: () -> Unit, icon: ImageVector) {
    val low = isLowScreen()
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.heightIn(min = if (low) BRIGHT_BUTTON_HEIGHT else LEAD_BUTTON_HEIGHT),
        contentPadding = buttonPadding(icon),
    ) {
        if (low) {
            ButtonLabel(label, icon)
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(LEAD_ICON_SIZE))
            Spacer(Modifier.width(Palvera.space.md))
            // The buttons' own face, only larger: titleLarge would bring the display face beside plain labels.
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = LEAD_TEXT_SIZE, lineHeight = LEAD_LINE_HEIGHT))
        }
    }
}

/** Beside a lead button: filled with the ink, so it stands out in both themes without the accent. */
@Composable
fun PopoutBrightButton(label: String, onClick: () -> Unit, icon: ImageVector? = null) {
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.onSurface,
            contentColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.heightIn(min = BRIGHT_BUTTON_HEIGHT),
        contentPadding = buttonPadding(icon),
    ) { ButtonLabel(label, icon) }
}

/** An icon takes room from the label; less side padding keeps two such buttons side by side on a narrow phone. */
private fun buttonPadding(icon: ImageVector?) =
    if (icon == null) ButtonDefaults.ContentPadding else ButtonDefaults.ButtonWithIconContentPadding

@Composable
private fun ButtonLabel(label: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(BUTTON_ICON_SIZE))
        Spacer(Modifier.width(Palvera.space.sm))
    }
    Text(label)
}

private val BUTTON_ICON_SIZE = 18.dp
private val LEAD_ICON_SIZE = 24.dp
private val LEAD_TEXT_SIZE = 20.sp
private val LEAD_LINE_HEIGHT = 24.sp
private val LEAD_BUTTON_HEIGHT = 64.dp
private val BRIGHT_BUTTON_HEIGHT = 44.dp
