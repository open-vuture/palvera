package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog

/** Nothing is written until Save, so the preview can follow every tap. */
@Composable
fun <T> PopoutChoice(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    preview: (@Composable (T) -> Unit)? = null,
    /** How an option's own name is set: a font list writes each name in its font. */
    labelStyleOf: (@Composable (T) -> TextStyle)? = null,
    footer: (@Composable (inHand: T) -> Unit)? = null,
    split: OptionSplit? = null,
    /** Sentences above the options, for a choice whose name alone does not say what it changes. */
    explanation: List<String> = emptyList(),
    /** The preview is a picture of its own (a widget on its wallpaper): no well and no margin round it. */
    previewIsPicture: Boolean = false,
    /** What the row says when [selected] only stands in for the stored value ("Mixed", 25%). */
    valueText: String? = null,
    /** The stored value is none of [options]: Save writes even the option shown as chosen. */
    selectedIsApproximate: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(false) }

    NavigationRow(title = title, value = valueText ?: labelOf(selected), onClick = { open = true })

    if (open) {
        ChoicePopout(
            title = title,
            options = options,
            selected = selected,
            labelOf = labelOf,
            labelStyleOf = labelStyleOf,
            preview = preview,
            footer = footer,
            split = split,
            explanation = explanation,
            previewIsPicture = previewIsPicture,
            onSave = { choice ->
                open = false
                if (choice != selected || selectedIsApproximate) onSelect(choice)
            },
            onDismiss = { open = false },
        )
    }
}

/** The popout itself; [PopoutChoice] is the usual way in. */
@Composable
fun <T> ChoicePopout(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSave: (T) -> Unit,
    onDismiss: () -> Unit,
    preview: (@Composable (T) -> Unit)? = null,
    labelStyleOf: (@Composable (T) -> TextStyle)? = null,
    footer: (@Composable (inHand: T) -> Unit)? = null,
    split: OptionSplit? = null,
    explanation: List<String> = emptyList(),
    previewIsPicture: Boolean = false,
) {
    // Saved by position, so a turn of the phone keeps an unsaved pick without a Saver for every T.
    var inHandIndex by rememberSaveable(selected) { mutableIntStateOf(options.indexOf(selected)) }
    // A removed option must not pass its place on: find the pick by value or fall back.
    var shownOptions by remember { mutableStateOf(options) }
    if (shownOptions != options) {
        val held = shownOptions.getOrNull(inHandIndex)
        inHandIndex = options.indexOf(held).takeIf { it >= 0 } ?: options.indexOf(selected)
        shownOptions = options
    }
    val inHand = options.getOrElse(inHandIndex) { selected }
    val colors = MaterialTheme.colorScheme

    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        // On a phone held sideways the explanation and preview stand beside the list.
        aside = if (explanation.isEmpty() && preview == null) null else {
            {
                Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.xl)) {
                    if (explanation.isNotEmpty()) Explanation(explanation)
                    if (preview != null && previewIsPicture) {
                        // A picture in a well would be two grounds, one inside the other.
                        preview(inHand)
                    } else if (preview != null) {
                        // A tone below the popout, so the band reads as a window onto the result.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(colors.surface)
                                .heightIn(min = PREVIEW_MIN_HEIGHT)
                                .padding(Palvera.space.md),
                            contentAlignment = Alignment.Center,
                        ) { preview(inHand) }
                    }
                }
            }
        },
        text = {
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = options.indexOf(selected).coerceAtLeast(0),
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.selectableGroup(),
                // A clear gap between options, so they never read as one packed block.
                verticalArrangement = Arrangement.spacedBy(Palvera.space.sm),
            ) {
                itemsIndexed(options) { index, option ->
                    // One item per option, its caption inside it: a lazy item lays several children over each other.
                    Column {
                        split?.titlesAt?.get(index)?.let { GroupCaption(it, first = index == 0) }
                        OptionRow(
                            label = labelOf(option),
                            labelStyle = labelStyleOf?.invoke(option) ?: MaterialTheme.typography.bodyLarge,
                            isChosen = option == inHand,
                            onClick = { inHandIndex = index },
                        )
                    }
                }
                if (footer != null) item { footer(inHand) }
            }
        },
        confirmButton = { PopoutButton(stringResource(R.string.common_save), { onSave(inHand) }) },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), onDismiss) },
        splitWhenLow = true,
    )
}

/** Keeps the product's own picks from being buried in the list. */
/** Captions over the options, by the index of the option each section starts at. */
class OptionSplit(val titlesAt: Map<Int, String>) {
    constructor(leadingTitle: String, leadingCount: Int, restTitle: String) : this(mapOf(0 to leadingTitle, leadingCount to restTitle))
}

@Composable
private fun GroupCaption(title: String, first: Boolean) {
    Text(
        text = title,
        // Clearly above the option names, in body ink: a small grey caption read as a hint, not a section.
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(
            start = Palvera.space.xs,
            top = if (first) 0.dp else Palvera.space.lg,
            bottom = Palvera.space.sm,
        ),
    )
}

@Composable
internal fun OptionRow(label: String, labelStyle: TextStyle, isChosen: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .background(if (isChosen) colors.primary else colors.surface)
            .selectable(selected = isChosen, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Palvera.space.lg),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = labelStyle,
            color = if (isChosen) colors.onPrimary else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Of the screen's height: room for the preview and a useful stretch of list, the page still visible round it. */
private val PREVIEW_MIN_HEIGHT = 96.dp
