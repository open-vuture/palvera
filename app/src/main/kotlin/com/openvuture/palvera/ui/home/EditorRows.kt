package com.openvuture.palvera.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.ClockAlignment
import com.openvuture.palvera.data.WidgetLook
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.ui.components.FrostedGround
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.settings.NavigationRow
import com.openvuture.palvera.ui.settings.PopoutChoice
import kotlin.math.abs
import kotlin.math.roundToInt

/** What every editor row needs to draw the widget as a choice would make it. */
internal class EditorScope(
    val widget: HomeItem.Widget,
    val look: WidgetLook,
    val aspect: Float,
    val wallpaper: ImageBitmap?,
    val onLook: ((WidgetLook) -> WidgetLook) -> Unit,
)

/** The widget on its wallpaper at its own proportions, placed by its alignment. */
@Composable
internal fun WidgetOnWallpaper(
    widget: HomeItem.Widget,
    wallpaper: ImageBitmap?,
    aspect: Float,
    modifier: Modifier,
    /** Of the band's width the widget may take; under 1 leaves it room to show its side. */
    widthShare: Float = 1f,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        val inset = STAGE_INSET * 2
        val width = minOf((maxWidth - inset) * widthShare, (maxHeight - inset) * aspect)
        // The widget inside the picture's ground, so a frosted block blurs the picture shown.
        FrostedGround(wallpaper, Modifier.fillMaxSize()) {
            val side = when (widget.look?.alignment) {
                ClockAlignment.Start -> Alignment.CenterStart
                ClockAlignment.End -> Alignment.CenterEnd
                else -> Alignment.Center
            }
            Box(modifier = Modifier.fillMaxSize().padding(STAGE_INSET), contentAlignment = side) {
                Box(modifier = Modifier.size(width, width / aspect)) {
                    HostedWidget(widget, editing = true, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

/** A look option as a row with its value, opening a popout with the widget previewed. */
@Composable
internal fun <T> EditorScope.LookChoice(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    lookWith: (WidgetLook, T) -> WidgetLook,
    onSelect: (T) -> Unit = { option -> onLook { lookWith(it, option) } },
    /** [selected] is the nearest option to a stored value that is none of them. */
    selectedIsApproximate: Boolean = false,
    valueText: String? = null,
    previewWidthShare: Float = 1f,
) {
    PopoutChoice(
        title = title,
        options = options,
        selected = selected,
        labelOf = labelOf,
        onSelect = onSelect,
        preview = { option ->
            WidgetOnWallpaper(widget.copy(look = lookWith(look, option)), wallpaper, aspect, Modifier.height(PREVIEW_HEIGHT), previewWidthShare)
        },
        previewIsPicture = true,
        valueText = valueText,
        selectedIsApproximate = selectedIsApproximate,
    )
}

/** A typed-value row with a popout field; [errorOf] holds Save back until the value is valid. */
@Composable
internal fun TextPopoutRow(
    title: String,
    value: String,
    placeholder: String,
    onSave: (String) -> Unit,
    errorOf: @Composable (String) -> String? = { null },
) {
    var open by rememberSaveable { mutableStateOf(false) }
    NavigationRow(title = title, value = value.ifEmpty { placeholder }, onClick = { open = true })
    if (!open) return

    var text by rememberSaveable(value) { mutableStateOf(value) }
    val error = errorOf(text)
    val save = {
        open = false
        if (text != value) onSave(text)
    }
    PopoutDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder) },
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (error == null) save() }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { PopoutButton(stringResource(R.string.common_save), save, enabled = error == null) },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), { open = false }) },
    )
}

/** Shares in tenths, for opacity and blur: a list of named steps instead of a slider. */
internal fun tenths(from: Int): List<Float> = (from..TENTHS).map { it / TENTHS.toFloat() }

internal fun percentOf(share: Float): String = "${(share * PERCENT).roundToInt()}%"

/** The step of [steps] nearest [value]: a share set by an older slider lies between them. */
internal fun nearest(steps: List<Float>, value: Float): Float = steps.minBy { abs(it - value) }

private const val TENTHS = 10
private const val PERCENT = 100f
private val STAGE_INSET = 8.dp
internal val PREVIEW_HEIGHT = 140.dp
