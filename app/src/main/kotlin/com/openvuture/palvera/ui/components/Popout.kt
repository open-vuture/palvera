package com.openvuture.palvera.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openvuture.palvera.ui.settings.SettingsColors
import com.openvuture.palvera.ui.theme.Palvera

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

/** A phone held sideways: no height for title, list and buttons stacked; tablets have it. */
@Composable
fun isLowScreen(): Boolean {
    val configuration = LocalConfiguration.current
    return configuration.screenHeightDp < LOW_SCREEN_HEIGHT_DP && configuration.screenWidthDp > configuration.screenHeightDp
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
    /** The action that leads, on a full line over the others; beside them on a low screen. */
    leadButton: (@Composable () -> Unit)? = null,
    /** A dialog on a phone held sideways: [text] beside the rest instead of under it. */
    sideBySideWhenLow: Boolean = false,
) {
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * MAX_HEIGHT_SHARE
    val low = isLowScreen()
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
                // Capped for a sideways cutout; three buttons in one row need the wide card.
                .widthIn(max = if (low && leadButton != null) WIDE_MAX_WIDTH else MAX_WIDTH)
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
                if (leadButton == null || low) {
                    EqualCells(stackWhenTight = true, mainIsFirst = leadButton != null) {
                        leadButton?.invoke()
                        dismissButton?.invoke()
                        confirmButton()
                    }
                } else {
                    LeadOverPair(leadButton) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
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

/** [lead] on a full line, then the pair, with the same gap between the rows as inside the pair. */
@Composable
private fun LeadOverPair(lead: @Composable () -> Unit, pair: @Composable () -> Unit) {
    // Without this, each button's invisible touch padding would double the gap; touches still reach 48dp.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
            EqualCells(content = lead)
            EqualCells(stackWhenTight = true, content = pair)
        }
    }
}

/** Its children side by side in equal widths across the whole row; none means no row. */
@Composable
private fun EqualCells(stackWhenTight: Boolean = false, mainIsFirst: Boolean = false, content: @Composable () -> Unit) {
    val gapDp = Palvera.space.sm
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        if (measurables.isEmpty()) return@Layout layout(0, 0) {}
        val gap = gapDp.roundToPx()
        val cell = (constraints.maxWidth - gap * (measurables.size - 1)) / measurables.size
        // A label that would wrap in its cell: the buttons stack at full width, the main one on top.
        if (stackWhenTight && measurables.any { it.maxIntrinsicWidth(Constraints.Infinity) > cell }) {
            val full = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)
            val stacked = (if (mainIsFirst) measurables else measurables.reversed()).map { it.measure(full) }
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

/** About a phone held upright: wider, a row of choices only stretches the eye's way across. */
private val MAX_WIDTH = 560.dp

/** Below this height a screen held sideways gets the split popout: a phone, not a tablet. */
private const val LOW_SCREEN_HEIGHT_DP = 480

/** The split popout runs long across a phone held sideways, but not across a whole wide window. */
private val WIDE_MAX_WIDTH = 720.dp

/** A popout leaves the screen's top and foot visible, so it reads as over the page. */
private const val MAX_HEIGHT_SHARE = 0.85f
