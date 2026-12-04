package com.openvuture.palvera.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperKind
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperSettings
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.ui.components.WallpaperFitDialog
import com.openvuture.palvera.ui.components.WallpaperTile
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** One orientation's library; tap puts it up, long press opens its fit dialog. */
@Composable
fun WallpaperGallery(
    context: SettingsContext,
    orientation: WallpaperOrientation,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val wallpaper = context.settings.wallpaper
    var kind by rememberSaveable { mutableStateOf(WallpaperKind.Static) }
    var fitting by remember { mutableStateOf<WallpaperEntry?>(null) }
    val shown = wallpaper.entriesFor(orientation).filter { it.kind == kind }
    val columns = if (orientation == WallpaperOrientation.Landscape) LANDSCAPE_COLUMNS else PORTRAIT_COLUMNS
    val rows = shown.chunked(columns)

    // Seeded with existing ids so only newly added pictures open their fit dialog.
    var knownIds by remember { mutableStateOf(wallpaper.entries.map { it.id }.toSet()) }
    LaunchedEffect(wallpaper.entries) {
        val added = wallpaper.entries.lastOrNull { it.id !in knownIds && it.orientation == orientation }
        knownIds = wallpaper.entries.map { it.id }.toSet()
        if (added != null) {
            kind = added.kind
            fitting = added
        }
    }

    val plate = MaterialTheme.colorScheme.surfaceContainerHigh
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().padding(horizontal = Palvera.space.lg),
        contentPadding = PaddingValues(top = Palvera.space.sm, bottom = Palvera.space.xxl),
    ) {
        item {
            ChoiceChips(
                options = WallpaperKind.entries,
                selected = kind,
                labelOf = { stringResource(if (it == WallpaperKind.Static) R.string.wallpaper_kind_static else R.string.wallpaper_kind_live) },
                onSelect = { kind = it },
                modifier = Modifier
                    .background(plate, MaterialTheme.shapes.small)
                    .padding(PLATE_INSET),
            )
            Spacer(Modifier.padding(top = Palvera.space.lg))
        }

        // One plate behind the whole grid, drawn per row so the rows stay lazy for a long library.
        itemsIndexed(rows, key = { _, row -> row.first().id }) { index, row ->
            val isFirst = index == 0
            val isLast = index == rows.lastIndex
            Row(
                horizontalArrangement = Arrangement.spacedBy(CELL_GAP),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(plate, rowShape(isFirst, isLast))
                    .padding(
                        start = PLATE_INSET,
                        end = PLATE_INSET,
                        top = if (isFirst) PLATE_INSET else 0.dp,
                        bottom = if (isLast) PLATE_INSET else CELL_GAP,
                    ),
            ) {
                row.forEach { entry ->
                    WallpaperTile(
                        entry = entry,
                        // The mark is this orientation's choice: what its wall shows.
                        isCurrent = entry.id == wallpaper.currentIdFor(orientation),
                        thumbnail = context.wallpaper.thumbnail,
                        // The picture already up stays put: a stray tap while scrolling rewrites nothing.
                        onSelect = { if (entry.id != wallpaper.currentIdFor(orientation)) context.wallpaper.onSet(entry.id, wallpaper.pickerTarget()) },
                        onFit = { fitting = entry },
                        modifier = Modifier.weight(1f),
                    )
                }
                // A short last row keeps the cell width of the full ones.
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }

    fitting?.let { entry ->
        WallpaperFitDialog(
            entry = entry,
            canvasSize = context.wallpaper.canvasFor(entry.orientation),
            thumbnail = context.wallpaper.thumbnail,
            onApply = {
                context.wallpaper.onRefit(it)
                fitting = null
            },
            onDelete = {
                context.wallpaper.onDelete(entry.id)
                fitting = null
            },
            onDismiss = { fitting = null },
        )
    }
}

/** The gallery's Add, in its top bar: a filled tile on the veil, as big as its word. */
@Composable
fun GalleryAddButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(start = Palvera.space.sm, end = Palvera.space.md),
        modifier = Modifier
            .padding(end = Palvera.space.md)
            .heightIn(min = GridMetrics.controlHeight),
    ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.padding(end = Palvera.space.xs))
        Text(stringResource(R.string.common_add))
    }
}

/** Where the picker puts a picture: the home screen, or home and lock; never the lock screen alone. */
internal fun WallpaperSettings.pickerTarget(): WallpaperTarget = target.takeIf { it in PICKER_TARGETS } ?: WallpaperTarget.Home

internal val PICKER_TARGETS = listOf(WallpaperTarget.Home, WallpaperTarget.Both)

@Composable
private fun rowShape(isFirst: Boolean, isLast: Boolean): RoundedCornerShape {
    val corner = TILE_RADIUS
    return RoundedCornerShape(
        topStart = if (isFirst) corner else 0.dp,
        topEnd = if (isFirst) corner else 0.dp,
        bottomStart = if (isLast) corner else 0.dp,
        bottomEnd = if (isLast) corner else 0.dp,
    )
}

private val PLATE_INSET = 12.dp
private val CELL_GAP = 8.dp

/** Three portrait pictures fit across a phone at a size that still shows the painting. */
private const val PORTRAIT_COLUMNS = 3

/** A landscape picture is wide already: one per row keeps it large enough to judge. */
private const val LANDSCAPE_COLUMNS = 1
