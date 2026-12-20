package com.openvuture.palvera.ui.island

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.NowPlaying
import com.openvuture.palvera.launcher.island.IslandContent
import com.openvuture.palvera.launcher.island.IslandEvent
import com.openvuture.palvera.ui.theme.IslandMetrics
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.Radius
import com.openvuture.palvera.ui.widgets.SeekBar
import com.openvuture.palvera.ui.widgets.TransportControls
import kotlinx.coroutines.delay

/** The opened panel. One layout per source, because the four have nothing to share. */
@Composable
fun IslandPanel(event: IslandEvent, actions: IslandActions, modifier: Modifier = Modifier) {
    when (val content = event.content) {
        is IslandContent.Media -> MediaPanel(content.nowPlaying, actions, modifier)
        is IslandContent.Notification -> TwoLinePanel(
            title = content.title.ifBlank { content.appLabel },
            body = content.text,
            modifier = modifier,
        )
        is IslandContent.Charging -> TwoLinePanel(
            title = chargingLine(content),
            body = if (content.isFull) stringResource(R.string.island_ready_to_unplug) else "",
            modifier = modifier,
        )
        is IslandContent.Alarm -> TwoLinePanel(
            title = clockTime(content.triggerAtMillis),
            body = alarmLine(content.triggerAtMillis),
            modifier = modifier,
        )
    }
}

@Composable
private fun MediaPanel(playing: NowPlaying, actions: IslandActions, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            playing.artwork?.let { artwork ->
                Image(
                    bitmap = artwork.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(IslandMetrics.expandedArtwork)
                        .clip(RoundedCornerShape(Radius.small)),
                )
                Spacer(Modifier.width(Palvera.space.md))
            }

            Column(Modifier.weight(1f)) {
                Text(
                    text = playing.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = playing.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (playing.duration != null) {
            Spacer(Modifier.padding(top = Palvera.space.sm))
            SeekBar(
                progress = rememberPlaybackProgress(playing),
                accent = MaterialTheme.colorScheme.primary,
                track = MaterialTheme.colorScheme.outline,
                // Shows the position only: a sideways drag on the island turns the page.
                onSeek = null,
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            // Filled plates never touch.
            horizontalArrangement = Arrangement.spacedBy(Palvera.space.md, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportControls(
                isPlaying = playing.isPlaying,
                tint = MaterialTheme.colorScheme.onSurface,
                size = IslandMetrics.playerButton,
                plate = IslandPlayerPlate,
                // Play and pause lead on the accent; skipping stays on the neutral plate (user, 2026-12-19).
                mainPlate = MaterialTheme.colorScheme.primary,
                mainTint = MaterialTheme.colorScheme.onPrimary,
                canSkipPrevious = playing.canSkipPrevious,
                canSkipNext = playing.canSkipNext,
                onPrevious = actions.onPrevious,
                onPlayPause = actions.onPlayPause,
                onNext = actions.onNext,
            )
        }
    }
}

@Composable
private fun TwoLinePanel(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (body.isNotBlank()) {
            Text(
                text = body,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


/** Position as draw-phase state, so a playing track never recomposes. */
@Composable
private fun rememberPlaybackProgress(playing: NowPlaying): State<Float> {
    val progress = remember(playing.packageName) { mutableFloatStateOf(0f) }
    var value by progress

    LaunchedEffect(playing) {
        while (true) {
            value = playing.progressAt(SystemClock.elapsedRealtime()) ?: 0f
            if (!playing.isPlaying) break
            delay(TICK_MS)
        }
    }

    return progress
}

private const val TICK_MS = 1_000L

/** Quiet plates for the player keys (user, 2026-12-19: white plates were too loud): a dark lift off the black. */
private val IslandPlayerPlate = androidx.compose.ui.graphics.Color(0xFF2A2A2A)

/** Which page is on show; the island turns pages with a sideways swipe. */
@Composable
internal fun PageDots(page: Int, pages: Int, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.island_page_of, page + 1, pages)
    Row(
        modifier
            .fillMaxWidth()
            .height(IslandMetrics.pageDotsHeight)
            .padding(bottom = Palvera.space.md)
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Palvera.space.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pages) { index ->
            Box(
                Modifier
                    .size(IslandMetrics.pageDot)
                    .background(
                        if (index == page) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        CircleShape,
                    ),
            )
        }
    }
}
