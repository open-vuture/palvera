package com.openvuture.palvera.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openvuture.palvera.R
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.ui.settings.SettingsIcons
import com.openvuture.palvera.ui.theme.Palvera

/** Shows the crop that will be applied, not the whole picture, since the crop is the setting. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WallpaperTile(
    entry: WallpaperEntry,
    isCurrent: Boolean,
    thumbnail: suspend (String, Int) -> Bitmap?,
    onSelect: () -> Unit,
    onFit: () -> Unit,
    /** Its size: a gallery cell's width at the picture's screen shape. */
    modifier: Modifier = Modifier,
) {
    val picture = rememberWallpaperThumbnail(entry.id, THUMBNAIL_EDGE, thumbnail)

    Box(
        modifier = modifier
            // A landscape picture's tile lies on its side, as its screen does.
            .aspectRatio(if (entry.orientation == WallpaperOrientation.Landscape) SCREEN_RATIO else 1f / SCREEN_RATIO)
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = onSelect, onLongClick = onFit),
    ) {
        CroppedWallpaper(picture = picture, entry = entry, modifier = Modifier.fillMaxSize())

        if (entry.isVideo) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(Palvera.space.xs)
                    .size(MARK),
            ) {
                Icon(imageVector = SettingsIcons.Play, contentDescription = stringResource(R.string.wallpaper_video), modifier = Modifier.padding(MARK_INSET))
            }
        }

        if (!isCurrent) return@Box

        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(Palvera.space.xs)
                .size(MARK),
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.wallpaper_on_the_wall),
                modifier = Modifier.padding(MARK_INSET),
            )
        }
    }
}

/** Enough pixels to judge the crop at a tile's size, far fewer than the stored copy. */
private const val THUMBNAIL_EDGE = 360

/** A phone's long side over its short one (20:9), so a tile has its screen's shape. */
private const val SCREEN_RATIO = 20f / 9f

private val MARK = 22.dp
private val MARK_INSET = 3.dp
