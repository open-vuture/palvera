package com.openvuture.palvera.ui.components

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.IconPack
import com.openvuture.palvera.launcher.IconSource
import com.openvuture.palvera.launcher.SearchResult
import com.openvuture.palvera.ui.theme.GridMetrics
import com.openvuture.palvera.ui.theme.Palvera

/** Where the picker gets its icons. Everything here is IO, so all of it suspends. */
data class IconChoices(
    val packs: List<IconPack>,
    /** Every installed app, for borrowing one icon from another. */
    val apps: List<SearchResult.App>,
    val labelFor: (SearchResult.App) -> String,
    val catalogueOf: suspend (packPackage: String) -> List<String>,
    val bitmapOf: suspend (packPackage: String, drawableName: String, sizePx: Int) -> Bitmap?,
)

/** Browses the pack's own catalogue: it holds icons that belong to no installed app. */
@Composable
fun IconPickerDialog(
    title: String,
    choices: IconChoices,
    appearanceKey: Any,
    onPick: (IconSource?) -> Unit,
    onDismiss: () -> Unit,
) {
    // The apps tab is always there; packs join it, one chip each.
    var selectedPack by remember { mutableStateOf(choices.packs.firstOrNull()?.packageName) }
    var query by remember { mutableStateOf("") }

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
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(
                        start = Palvera.space.lg,
                        end = Palvera.space.lg,
                        top = Palvera.space.lg,
                    ),
                )

                Sources(
                    packs = choices.packs,
                    selected = selectedPack,
                    onSelect = { selectedPack = it },
                )

                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Palvera.space.lg, vertical = Palvera.space.sm),
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    placeholder = { Text(stringResource(R.string.home_icon_search_pack)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                )

                val pack = selectedPack
                if (pack == null) {
                    AppIcons(
                        apps = choices.apps.filter {
                            choices.labelFor(it).contains(query, ignoreCase = true)
                        },
                        labelFor = choices.labelFor,
                        appearanceKey = appearanceKey,
                        onPick = { onPick(IconSource.BorrowedApp(it.app.componentKey)) },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    PackIcons(
                        packPackage = pack,
                        query = query,
                        choices = choices,
                        onPick = { name -> onPick(IconSource.PackDrawable(pack, name)) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Palvera.space.md),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.home_icon_use_original)) }
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
                }
            }
        }
    }
}

/** One chip per source: the installed apps, then every pack on the device. */
@Composable
private fun Sources(packs: List<IconPack>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            horizontal = Palvera.space.lg,
            vertical = Palvera.space.sm,
        ),
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm),
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.home_icon_installed_apps)) },
            )
        }
        items(packs, key = { it.packageName }) { pack ->
            FilterChip(
                selected = selected == pack.packageName,
                onClick = { onSelect(pack.packageName) },
                label = { Text(pack.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
private fun PackIcons(
    packPackage: String,
    query: String,
    choices: IconChoices,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Catalogue parsing is file IO over thousands of drawables: read once per pack, off the first frame.
    var catalogue by remember(packPackage) { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(packPackage) { catalogue = choices.catalogueOf(packPackage) }

    val names = catalogue
    if (names == null) {
        Message(stringResource(R.string.home_icon_reading_pack), modifier)
        return
    }

    val matching = if (query.isEmpty()) {
        names
    } else {
        names.filter { it.contains(query.replace(' ', '_'), ignoreCase = true) }
    }
    if (matching.isEmpty()) {
        Message(stringResource(R.string.home_icon_no_match), modifier)
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = GridMetrics.cell),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Palvera.space.lg),
        horizontalArrangement = Arrangement.spacedBy(GridMetrics.gutter),
        verticalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        items(matching, key = { it }) { name ->
            PackIcon(
                packPackage = packPackage,
                drawableName = name,
                bitmapOf = choices.bitmapOf,
                onClick = { onPick(name) },
            )
        }
    }
}

/** One drawable out of a pack, rasterised when it scrolls into view and not before. */
@Composable
private fun PackIcon(
    packPackage: String,
    drawableName: String,
    bitmapOf: suspend (String, String, Int) -> Bitmap?,
    onClick: () -> Unit,
) {
    val sizePx = with(LocalDensity.current) { GridMetrics.icon.roundToPx() }
    var bitmap by remember(packPackage, drawableName) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(packPackage, drawableName, sizePx) {
        bitmap = bitmapOf(packPackage, drawableName, sizePx)
    }

    Box(
        modifier = Modifier
            .size(GridMetrics.cell)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = drawableName,
                modifier = Modifier.size(GridMetrics.icon),
            )
        }
    }
}

@Composable
private fun AppIcons(
    apps: List<SearchResult.App>,
    labelFor: (SearchResult.App) -> String,
    appearanceKey: Any,
    onPick: (SearchResult.App) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = GridMetrics.cell),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Palvera.space.lg),
        horizontalArrangement = Arrangement.spacedBy(GridMetrics.gutter),
        verticalArrangement = Arrangement.spacedBy(Palvera.space.md),
    ) {
        items(apps, key = { it.app.componentKey }) { result ->
            AppIcon(
                label = labelFor(result),
                icon = rememberAppIcon(result.app.componentKey, GridMetrics.icon, appearanceKey),
                iconSize = GridMetrics.icon,
                onClick = { onPick(result) },
                onLongClick = null,
                labelOnWallpaper = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Message(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val DIALOG_WIDTH = 0.94f
private const val DIALOG_HEIGHT = 0.88f
