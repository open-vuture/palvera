package com.openvuture.palvera.ui.wallpaper

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperKind
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.launcher.WallpaperCandidate
import com.openvuture.palvera.ui.settings.SegmentedChoice
import com.openvuture.palvera.ui.settings.SettingsIcons
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.components.PopoutSecondaryButton
import com.openvuture.palvera.ui.components.PopoutButton
import com.openvuture.palvera.ui.components.PopoutDialog

/** Each starts on the orientation its shape suggests; videos sort to Live by type. */
@Composable
fun WallpaperSortDialog(
    candidates: List<WallpaperCandidate>,
    preview: suspend (WallpaperCandidate, Int) -> Bitmap?,
    onAdd: (List<Pair<WallpaperCandidate, WallpaperOrientation>>) -> Unit,
    onCancel: () -> Unit,
) {
    val chosen = remember(candidates) { mutableStateListOf(*candidates.map { it.shapedFor }.toTypedArray()) }

    PopoutDialog(
        onDismissRequest = onCancel,
        title = { Text(pluralStringResource(R.plurals.wallpaper_sort_title, candidates.size, candidates.size)) },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(Palvera.space.sm),
                modifier = Modifier.heightIn(max = LIST_HEIGHT),
            ) {
                itemsIndexed(candidates, key = { _, candidate -> candidate.uri.toString() }) { index, candidate ->
                    CandidateRow(
                        candidate = candidate,
                        orientation = chosen[index],
                        preview = preview,
                        onChoose = { chosen[index] = it },
                    )
                }
            }
        },
        confirmButton = {
            PopoutButton(stringResource(R.string.common_add), { onAdd(candidates.zip(chosen)) })
        },
        dismissButton = { PopoutSecondaryButton(stringResource(R.string.common_cancel), onCancel) },
    )
}

@Composable
private fun CandidateRow(
    candidate: WallpaperCandidate,
    orientation: WallpaperOrientation,
    preview: suspend (WallpaperCandidate, Int) -> Bitmap?,
    onChoose: (WallpaperOrientation) -> Unit,
) {
    // The choice runs the card's full width under the picture: beside it, "Landscape" was cut to "Lan...".
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Column(modifier = Modifier.padding(top = Palvera.space.md)) {
            Box(modifier = Modifier.padding(horizontal = Palvera.space.md)) { CandidatePreview(candidate, preview) }
            SegmentedChoice(
                title = stringResource(if (candidate.kind == WallpaperKind.Live) R.string.wallpaper_video else R.string.wallpaper_picture),
                options = WallpaperOrientation.entries,
                selected = orientation,
                labelOf = { stringResource(it.labelRes) },
                iconOf = { if (it == WallpaperOrientation.Portrait) SettingsIcons.Portrait else SettingsIcons.Landscape },
                onSelect = onChoose,
            )
        }
    }
}

/** The file itself, in its own shape, so the suggested orientation can be judged at a glance. */
@Composable
private fun CandidatePreview(candidate: WallpaperCandidate, preview: suspend (WallpaperCandidate, Int) -> Bitmap?) {
    var still by remember(candidate.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(candidate.uri) { still = preview(candidate, PREVIEW_EDGE) }

    val portrait = candidate.shapedFor == WallpaperOrientation.Portrait
    val frame = if (portrait) Modifier.size(width = SHORT_SIDE, height = LONG_SIDE) else Modifier.size(width = LONG_SIDE, height = SHORT_SIDE)
    Box(
        contentAlignment = Alignment.Center,
        modifier = frame
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        still?.let { Image(bitmap = it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
        if (candidate.kind == WallpaperKind.Live) {
            Icon(
                imageVector = SettingsIcons.Play,
                contentDescription = stringResource(R.string.wallpaper_video),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .size(PLAY_MARK)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(Palvera.space.xs),
            )
        }
    }
}

private const val PREVIEW_EDGE = 240
private val LONG_SIDE = 96.dp
private val SHORT_SIDE = 54.dp
private val PLAY_MARK = 24.dp
private val LIST_HEIGHT = 440.dp
