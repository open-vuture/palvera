package com.openvuture.palvera.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.menu.MenuIcons
import com.openvuture.palvera.ui.settings.SettingsColors
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.SwitchColors

/** One frame for every popout; slots are named like AlertDialog's so dialogs move over by name. */
@Composable
fun PopoutDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    /** What explains or shows the choice (an explanation, a preview): beside the list on a low screen. */
    aside: (@Composable () -> Unit)? = null,
    /** Only for lists: a sentence or field would stand in a near screen-sized card. */
    splitWhenLow: Boolean = false,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PopoutCard(
            title = title,
            text = text,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            aside = aside,
            sideBySideWhenLow = splitWhenLow,
        )
    }
}

/** The popout frame without its own window, for cards in the launcher's own layer. */
@Composable
fun PopoutCard(
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    titleEnd: (@Composable () -> Unit)? = null,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    aside: (@Composable () -> Unit)? = null,
    /** A dialog on a phone held sideways: [text] beside the rest instead of under it. */
    sideBySideWhenLow: Boolean = false,
) {
    val configuration = LocalConfiguration.current
    val maxHeight = configuration.screenHeightDp.dp * MAX_HEIGHT_SHARE
    // Sideways a phone has no height for title, list and buttons stacked; tablets do.
    val low = configuration.screenHeightDp < LOW_SCREEN_HEIGHT_DP && configuration.screenWidthDp > configuration.screenHeightDp
    if (sideBySideWhenLow && low) {
        SideBySideCard(title, text, confirmButton, dismissButton, aside, titleStyle, maxHeight)
        return
    }
    SettingsColors {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = modifier
                // Capped, or a sideways phone's cutout-shifted dialog ran off the screen.
                .widthIn(max = MAX_WIDTH)
                .fillMaxWidth()
                .padding(horizontal = Palvera.space.lg)
                .heightIn(max = maxHeight),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = Palvera.space.lg, vertical = Palvera.space.xl),
                // Clear air between title, content and actions so nothing reads packed.
                verticalArrangement = Arrangement.spacedBy(Palvera.space.xl),
            ) {
                header?.invoke()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) { ProvideTextStyle(titleStyle) { title() } }
                    titleEnd?.invoke()
                }
                aside?.let { ProvideTextStyle(MaterialTheme.typography.bodyLarge) { it() } }
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    ProvideTextStyle(MaterialTheme.typography.bodyLarge) { text() }
                }
                EqualCells(stackWhenTight = true) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

/** Low, wide screens: title, aside and actions left, [text] right at full height. */
@Composable
private fun SideBySideCard(
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)?,
    aside: (@Composable () -> Unit)?,
    titleStyle: TextStyle,
    height: Dp,
) {
    SettingsColors {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .widthIn(max = WIDE_MAX_WIDTH)
                .fillMaxWidth()
                .padding(horizontal = Palvera.space.lg)
                .height(height),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = Palvera.space.lg, vertical = Palvera.space.xl),
                horizontalArrangement = Arrangement.spacedBy(Palvera.space.xl),
            ) {
                // With no aside, the left side takes a third, not a half standing empty.
                Column(
                    modifier = Modifier.weight(if (aside == null) 1f else 2f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(Palvera.space.xl),
                ) {
                    ProvideTextStyle(titleStyle) { title() }
                    Box(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        aside?.let { ProvideTextStyle(MaterialTheme.typography.bodyLarge) { it() } }
                    }
                    // 40dp above the actions, or a preview scrolled to its end sat on them.
                    Box(modifier = Modifier.padding(top = Palvera.space.lg)) {
                        EqualCells {
                            dismissButton?.invoke()
                            confirmButton()
                        }
                    }
                }
                Box(modifier = Modifier.weight(2f).fillMaxHeight()) {
                    ProvideTextStyle(MaterialTheme.typography.bodyLarge) { text() }
                }
            }
        }
    }
}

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

/** Its children side by side in equal widths across the whole row; none means no row. */
@Composable
private fun EqualCells(stackWhenTight: Boolean = false, content: @Composable () -> Unit) {
    val gapDp = Palvera.space.sm
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(0, 0) {}
        val gap = gapDp.roundToPx()
        val cell = (constraints.maxWidth - gap * (measurables.size - 1)) / measurables.size
        // A label that would wrap in its cell: the buttons stack at full width, the main one on top.
        if (stackWhenTight && measurables.any { it.maxIntrinsicWidth(Constraints.Infinity) > cell }) {
            val full = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)
            val stacked = measurables.reversed().map { it.measure(full) }
            val height = stacked.sumOf { it.height } + gap * (stacked.size - 1)
            return@Layout layout(constraints.maxWidth, height) {
                var y = 0
                stacked.forEach { placeable ->
                    placeable.place(0, y)
                    y += placeable.height + gap
                }
            }
        }
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = cell, maxWidth = cell, minHeight = 0)) }
        val height = placeables.maxOf { it.height }
        layout(constraints.maxWidth, height) {
            placeables.forEachIndexed { index, placeable -> placeable.place(index * (cell + gap), 0) }
        }
    }
}

private val BUTTON_ICON_SIZE = 18.dp

/** About a phone held upright: wider, a row of choices only stretches the eye's way across. */
private val MAX_WIDTH = 560.dp

/** Below this height a screen held sideways gets the split popout: a phone, not a tablet. */
private const val LOW_SCREEN_HEIGHT_DP = 480

/** The split popout runs long across a phone held sideways, but not across a whole wide window. */
private val WIDE_MAX_WIDTH = 720.dp

/** A popout leaves the screen's top and foot visible, so it reads as over the page. */
private const val MAX_HEIGHT_SHARE = 0.85f
