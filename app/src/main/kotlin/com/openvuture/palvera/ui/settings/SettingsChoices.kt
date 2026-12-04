package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** Filled accent chips: Material's grey selected segment barely read as chosen on a grey card. */
@Composable
fun <T> SegmentedChoice(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    /** A picture of each option, for choices that have a shape (P32: shapes are not words alone). */
    iconOf: ((T) -> ImageVector)? = null,
) {
    // A setting is a tile with its value; only picture-drawn view switches stay a row of chips.
    if (iconOf == null) {
        PopoutChoice(title = title, options = options, selected = selected, labelOf = labelOf, onSelect = onSelect)
        return
    }
    Column(
        modifier = Modifier.padding(
            horizontal = Palvera.space.md,
            vertical = Palvera.space.sm,
        ),
    ) {
        RowTitle(title)
        ChoiceChips(options, selected, labelOf, onSelect, iconOf = iconOf)
    }
}

/** Equal cells: chips as wide as their word left a ragged stub beside empty card. */
@Composable
fun <T> ChoiceChips(
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    iconOf: ((T) -> ImageVector)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
    ) {
        for (option in options) {
            ChoiceChip(
                label = labelOf(option),
                icon = iconOf?.invoke(option),
                isSelected = option == selected,
                onClick = { onSelect(option) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ChoiceChip(label: String, icon: ImageVector?, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = isSelected,
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) colors.primary else colors.surface,
        contentColor = if (isSelected) colors.onPrimary else colors.onSurface,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = GridMetrics.controlHeight)
            .semantics { role = Role.RadioButton },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Palvera.space.xs, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = Palvera.space.md),
        ) {
            if (icon != null) Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(CHIP_ICON))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Not a lazy grid: a scrolling grid inside the scrolling settings list fights over the pointer. */
@Composable
fun <T> TileChoice(
    title: String,
    options: List<T>,
    selected: T,
    columns: Int,
    onSelect: (T) -> Unit,
    tile: @Composable (T) -> Unit,
) {
    Column(
        modifier = Modifier.selectableGroup().padding(
            horizontal = Palvera.space.md,
            vertical = Palvera.space.sm,
        ),
        verticalArrangement = Arrangement.spacedBy(Palvera.space.sm),
    ) {
        RowTitle(title)

        for (row in options.chunked(columns)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm)) {
                for (option in row) {
                    ChoiceTile(
                        isSelected = option == selected,
                        onClick = { onSelect(option) },
                        modifier = Modifier.weight(1f),
                    ) {
                        tile(option)
                    }
                }
                // Keeps the last row's tiles the same width as every other row's.
                repeat(columns - row.size) { Box(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

/** The fill is the only marker: a border or check would cover what tells previews apart. */
@Composable
fun ChoiceTile(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = MaterialTheme.shapes.small

    Box(
        modifier = modifier
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clip(shape)
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
            )
            // Selectable, not clickable: TalkBack cannot see the fill that marks the choice.
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(Palvera.space.sm),
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

/** The one line of text a choice is allowed: what is being chosen, not what the options mean. */
@Composable
private fun RowTitle(title: String) {
    // A choice whose group heading already says what it is has no title of its own.
    if (title.isEmpty()) return
    Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(bottom = Palvera.space.xs),
    )
}

private val CHIP_ICON = 18.dp
