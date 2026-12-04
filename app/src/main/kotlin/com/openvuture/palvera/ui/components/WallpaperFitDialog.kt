package com.openvuture.palvera.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperFit
import com.openvuture.palvera.ui.settings.ChoiceTile
import com.openvuture.palvera.ui.settings.WallpaperFitTile
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.Stroke
import kotlin.math.roundToInt

/** Fit, zoom and position of one picture, previewed by [CroppedWallpaper]; dragging sets offset. */
@Composable
fun WallpaperFitDialog(
    entry: WallpaperEntry,
    canvasSize: Pair<Int, Int>,
    thumbnail: suspend (String, Int) -> Bitmap?,
    onApply: (WallpaperEntry) -> Unit,
    /** Deletes the picture from the library; called only once the user confirmed. */
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(entry.id) { mutableStateOf(entry) }
    var confirmDelete by rememberSaveable(entry.id) { mutableStateOf(false) }
    val picture = rememberWallpaperThumbnail(entry.id, PREVIEW_EDGE, thumbnail)

    val (canvasWidth, canvasHeight) = canvasSize
    val screenRatio = canvasWidth.toFloat() / canvasHeight.coerceAtLeast(1)

    PopoutDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wallpaper_fit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Palvera.space.xl)) {
                FitPreview(
                    picture = picture,
                    entry = draft,
                    screenRatio = screenRatio,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    onPan = { x, y ->
                        draft = draft.copy(
                            offsetX = (draft.offsetX + x).coerceIn(-1f, 1f),
                            offsetY = (draft.offsetY + y).coerceIn(-1f, 1f),
                        )
                    },
                )

                FitChoice(
                    selected = draft.fit,
                    onSelect = { draft = draft.copy(fit = it) },
                )

                Text(
                    text = stringResource(R.string.wallpaper_fit_zoom, (draft.zoom * PERCENT).roundToInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = draft.zoom,
                    onValueChange = { draft = draft.copy(zoom = it) },
                    valueRange = WallpaperEntry.MIN_ZOOM..WallpaperEntry.MAX_ZOOM,
                )
            }
        },
        // Delete, Cancel, Save: every popout ends in Cancel and Save.
        confirmButton = {
            PopoutSecondaryButton(stringResource(R.string.common_cancel), onDismiss)
            PopoutButton(stringResource(R.string.common_save), { onApply(draft) })
        },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_delete), { confirmDelete = true }) },
    )

    if (confirmDelete) {
        PopoutDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.wallpaper_delete_title)) },
            text = { Text(stringResource(R.string.wallpaper_delete_text)) },
            confirmButton = {
                PopoutButton(stringResource(R.string.common_delete), {
                    confirmDelete = false
                    onDelete()
                })
            },
            dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), { confirmDelete = false }) },
        )
    }
}

/** One pointer loop for the drag: two `pointerInput`s on one area race for the pointer stream. */
@Composable
private fun FitPreview(
    picture: Bitmap?,
    entry: WallpaperEntry,
    screenRatio: Float,
    onPan: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentPan by rememberUpdatedState(onPan)

    Box(
        // Height fixed, width follows: sized from width, a portrait preview overran the dialog title.
        modifier = modifier
            .height(PREVIEW_HEIGHT)
            .aspectRatio(screenRatio.coerceIn(MIN_RATIO, MAX_RATIO), matchHeightConstraintsFirst = true)
            .clip(MaterialTheme.shapes.small)
            .border(Stroke.border, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        CroppedWallpaper(
            picture = picture,
            entry = entry,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        var previous = down.position
                        down.consume()

                        while (true) {
                            val change = awaitPointerEvent().changes
                                .firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break

                            val moved = change.position - previous
                            previous = change.position
                            change.consume()

                            // Offset runs -1..1 across the frame; inverted so dragging left reveals the right side.
                            currentPan(
                                -moved.x / size.width * PAN_RANGE,
                                -moved.y / size.height * PAN_RANGE,
                            )
                        }
                    }
                },
        )
    }
}

/** The three fits, drawn. A picture inside a frame says more than the word "Fill" does. */
@Composable
private fun FitChoice(selected: WallpaperFit, onSelect: (WallpaperFit) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
    ) {
        for (fit in WallpaperFit.entries) {
            ChoiceTile(
                isSelected = fit == selected,
                onClick = { onSelect(fit) },
                modifier = Modifier.weight(1f),
            ) {
                WallpaperFitTile(fit)
            }
        }
    }
}

/** Enough pixels for the preview to be judged, far fewer than the stored copy. */
private const val PREVIEW_EDGE = 720
private val PREVIEW_HEIGHT = 220.dp

/** A drag across the whole frame covers the whole offset range, which is -1 to 1. */
private const val PAN_RANGE = 2f

/** A screen shape outside this is a device this preview would be unusable on either way. */
private const val MIN_RATIO = 0.3f
private const val MAX_RATIO = 2.5f

private const val PERCENT = 100f
