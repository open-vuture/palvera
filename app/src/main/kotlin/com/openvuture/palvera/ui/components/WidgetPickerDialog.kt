package com.openvuture.palvera.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import com.openvuture.palvera.ui.settings.SettingsIcons
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openvuture.palvera.R
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.launcher.WidgetChoice
import com.openvuture.palvera.launcher.WidgetGroup
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Motion
import com.openvuture.palvera.ui.theme.Palvera
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How the picker reads its artwork, all of it off the main thread. */
data class WidgetArtwork(
    val previewOf: (WidgetChoice, Int) -> Bitmap?,
    val appIconOf: (String, Int) -> Bitmap?,
)

/** Grouped by app, one section open at a time, so the list never becomes a long scroll. */
@Composable
fun WidgetPickerDialog(
    groups: List<WidgetGroup>,
    artwork: WidgetArtwork,
    onPick: (WidgetChoice) -> Unit,
    onPickNative: (NativeWidget) -> Unit,
    onDismiss: () -> Unit,
) {
    var expanded by remember { mutableStateOf<String?>(null) }
    // Alphabetical in the language shown, so a list that grows stays findable.
    val context = LocalContext.current
    val nativeByName = remember(context) { NativeWidget.entries.sortedBy { context.getString(it.labelRes) } }

    // Not an AlertDialog: its 560dp cap and content sizing make a tiny scroll box.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(DIALOG_WIDTH)
                .fillMaxHeight(DIALOG_HEIGHT),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = stringResource(R.string.home_add_widget),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(
                        start = Palvera.space.lg,
                        end = Palvera.space.lg,
                        top = Palvera.space.lg,
                        bottom = Palvera.space.sm,
                    ),
                )

                if (groups.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_widget_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Palvera.space.lg),
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        horizontal = Palvera.space.sm,
                        vertical = Palvera.space.sm,
                    ),
                ) {
                    // The launcher's own widgets first and never folded away.
                    item {
                        Text(
                            text = stringResource(R.string.home_widget_picker_native),
                            // Never below the rows it heads: titleLarge over bodyLarge, in body ink (G4).
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(
                                start = Palvera.space.md,
                                top = Palvera.space.sm,
                                bottom = Palvera.space.xs,
                            ),
                        )
                    }

                    items(nativeByName, key = { it.name }) { widget ->
                        NativeRow(widget) { onPickNative(widget) }
                    }

                    item {
                        Text(
                            text = stringResource(R.string.home_widget_picker_apps),
                            // Never below the rows it heads: titleLarge over bodyLarge, in body ink (G4).
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(
                                start = Palvera.space.md,
                                top = Palvera.space.lg,
                                bottom = Palvera.space.xs,
                            ),
                        )
                    }

                    items(groups, key = { it.packageName }) { group ->
                        AppSection(
                            group = group,
                            artwork = artwork,
                            expanded = expanded == group.packageName,
                            onToggle = {
                                expanded =
                                    if (expanded == group.packageName) null else group.packageName
                            },
                            onPick = onPick,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Palvera.space.md),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
                }
            }
        }
    }
}

/** One of the launcher's own widgets: its icon and its name, nothing more. */
@Composable
private fun NativeRow(widget: NativeWidget, onPick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onPick)
            .padding(horizontal = Palvera.space.sm, vertical = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        // The glyph at 76 % in the full icon box: names stay in line with the other apps' widgets below.
        Box(modifier = Modifier.size(GridMetrics.icon), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = widget.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(GridMetrics.icon * NATIVE_GLYPH_SHARE),
            )
        }
        Text(stringResource(widget.labelRes), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

private fun NativeWidget.icon(): ImageVector = when (this) {
    NativeWidget.Clock -> SettingsIcons.Clock
    NativeWidget.Weather -> SettingsIcons.Weather
    NativeWidget.Agenda -> SettingsIcons.Agenda
    NativeWidget.Timer -> SettingsIcons.Timer
    NativeWidget.Alarm -> SettingsIcons.Alarm
    NativeWidget.Battery -> SettingsIcons.Battery
    NativeWidget.Countdown -> SettingsIcons.Countdown
}

@Composable
private fun AppSection(
    group: WidgetGroup,
    artwork: WidgetArtwork,
    expanded: Boolean,
    onToggle: () -> Unit,
    onPick: (WidgetChoice) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AppRow(group, artwork, expanded, onToggle)

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(Motion.entering()),
            exit = shrinkVertically(Motion.leaving()),
        ) {
            Column(
                modifier = Modifier.padding(
                    start = Palvera.space.xxl,
                    bottom = Palvera.space.sm,
                ),
                verticalArrangement = Arrangement.spacedBy(Palvera.space.xs),
            ) {
                group.choices.forEach { choice ->
                    ChoiceRow(choice, artwork) { onPick(choice) }
                }
            }
        }
    }
}

@Composable
private fun AppRow(
    group: WidgetGroup,
    artwork: WidgetArtwork,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val sizePx = with(LocalDensity.current) { GridMetrics.icon.roundToPx() }
    val icon = rememberBitmap(group.packageName, sizePx) { artwork.appIconOf(group.packageName, sizePx) }
    val arrow by animateFloatAsState(
        targetValue = if (expanded) EXPANDED_ARROW else 0f,
        animationSpec = Motion.quick(),
        label = "sectionArrow",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onToggle)
            .padding(horizontal = Palvera.space.sm, vertical = Palvera.space.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        Artwork(icon, GridMetrics.icon)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.appLabel,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.home_widget_picker_count, group.choices.size, group.choices.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = stringResource(if (expanded) R.string.common_collapse else R.string.common_expand),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(arrow),
        )
    }
}

@Composable
private fun ChoiceRow(choice: WidgetChoice, artwork: WidgetArtwork, onPick: () -> Unit) {
    val sizePx = with(LocalDensity.current) { GridMetrics.icon.roundToPx() }
    val preview = rememberBitmap(choice.key, sizePx) { artwork.previewOf(choice, sizePx) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GridMetrics.minimumTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onPick)
            .padding(horizontal = Palvera.space.sm, vertical = Palvera.space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        Artwork(preview, GridMetrics.icon)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = choice.label,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(
                    if (choice.needsConfiguration) R.plurals.home_widget_picker_rows_setup else R.plurals.home_widget_picker_rows,
                    choice.minHeightCells,
                    choice.minHeightCells,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Artwork(bitmap: Bitmap?, size: Dp) {
    if (bitmap == null) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            modifier = Modifier.size(size),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        modifier = Modifier.size(size),
    )
}

/** Decoded off the main thread: full-resolution previews stall the dialog opening. */
@Composable
private fun rememberBitmap(key: String, sizePx: Int, load: () -> Bitmap?): Bitmap? {
    var bitmap by remember(key, sizePx) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(key, sizePx) {
        bitmap = withContext(Dispatchers.Default) { load() }
    }
    return bitmap
}

/** Points down when collapsed, up when open. */
private const val EXPANDED_ARROW = 180f

/** Nearly the whole screen. A picker of every installed app has to be read, not squinted at. */
private const val DIALOG_WIDTH = 0.94f
private const val DIALOG_HEIGHT = 0.88f

/** Palvera's own line glyphs read larger than the other apps' filled previews at the same box. */
private const val NATIVE_GLYPH_SHARE = 0.76f
