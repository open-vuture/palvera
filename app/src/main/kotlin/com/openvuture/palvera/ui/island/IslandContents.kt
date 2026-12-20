package com.openvuture.palvera.ui.island

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.island.IslandContent
import com.openvuture.palvera.launcher.island.IslandEvent
import com.openvuture.palvera.ui.theme.Palvera
import com.openvuture.palvera.ui.theme.Radius
import com.openvuture.palvera.ui.widgets.ScrollingText
import java.util.Date
import java.util.concurrent.TimeUnit

/** What the capsule can do when it is touched. Supplied by the service, never built here. */
data class IslandActions(
    val onToggle: () -> Unit,
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onOpen: (IslandEvent) -> Unit,
    /** A swipe up on the opened panel: a notification goes, a standing page is muted until unlock. */
    val onSwipeAway: (key: String) -> Unit,
    /** A tap outside the opened panel: it closes, and what it showed counts as read. */
    val onDismiss: () -> Unit,
    /** Two quick taps where the camera is: runs whatever the camera double tap gesture is bound to. */
    val onCameraDoubleTap: () -> Unit = {},
    /** A sideways swipe on the island: plus one is the next page, minus one the previous. */
    val onTurnPage: (Int) -> Unit = {},
)

/** The glyph on the left of the camera. An app's own artwork wherever there is one. */
@Composable
fun IslandLeading(event: IslandEvent, size: Dp, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.primary

    when (val content = event.content) {
        is IslandContent.Media -> {
            val artwork = content.nowPlaying.artwork
            if (artwork == null) {
                MediaGlyph(tint, size, modifier)
            } else {
                Image(
                    bitmap = artwork.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier.size(size).clip(RoundedCornerShape(Radius.extraSmall)),
                )
            }
        }

        is IslandContent.Notification -> {
            val icon = content.icon
            if (icon == null) {
                NotificationGlyph(tint, size, modifier)
            } else {
                Image(
                    bitmap = icon.asImageBitmap(),
                    contentDescription = null,
                    // A notification's small icon is a mono silhouette, so tint it.
                    colorFilter = ColorFilter.tint(tint),
                    modifier = modifier.size(size),
                )
            }
        }

        is IslandContent.Charging -> ChargingGlyph(tint, size, modifier)
        is IslandContent.Alarm -> AlarmGlyph(tint, size, modifier)
    }
}

/** The small mark on the right of the camera: the state, in as few characters as it takes. */
@Composable
fun IslandTrailing(event: IslandEvent, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        when (val content = event.content) {
            is IslandContent.Media -> PlaybackDot(content.nowPlaying.isPlaying)

            is IslandContent.Charging -> Label("${content.percent}%")

            is IslandContent.Alarm -> Label(clockTime(content.triggerAtMillis))

            // At this size the app name is the only readable part of a notification.
            is IslandContent.Notification -> Label(content.appLabel, maxChars = APP_LABEL_CHARS)
        }
    }
}

@Composable
private fun Label(text: String, maxChars: Int = Int.MAX_VALUE) {
    Text(
        text = if (text.length > maxChars) text.take(maxChars) else text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Filled while something plays, hollow while it is paused. State, without motion. */
@Composable
private fun PlaybackDot(isPlaying: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(Palvera.space.sm)
            .clip(CircleShape)
            .background(if (isPlaying) accent else MaterialTheme.colorScheme.outline),
    )
}

@Composable
internal fun chargingLine(content: IslandContent.Charging): String = when {
    content.isFull -> stringResource(R.string.island_battery_full)
    content.isCharging -> stringResource(R.string.island_charging_percent, content.percent)
    else -> stringResource(R.string.island_unplugged_percent, content.percent)
}

@Composable
internal fun alarmLine(triggerAtMillis: Long): String {
    val remaining = triggerAtMillis - System.currentTimeMillis()
    if (remaining <= 0) return stringResource(R.string.island_alarm)

    val hours = TimeUnit.MILLISECONDS.toHours(remaining)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(remaining) % MINUTES_PER_HOUR

    return when {
        hours > 0 -> stringResource(R.string.island_alarm_in_hours, hours, minutes)
        minutes > 0 -> stringResource(R.string.island_alarm_in_minutes, minutes)
        else -> stringResource(R.string.island_alarm_soon)
    }
}

/** The device's own 12- or 24-hour setting, never a pattern of ours. */
@Composable
internal fun clockTime(triggerAtMillis: Long): String {
    val context = LocalContext.current
    return remember(triggerAtMillis, context) {
        DateFormat.getTimeFormat(context).format(Date(triggerAtMillis))
    }
}

private const val MINUTES_PER_HOUR = 60
private const val APP_LABEL_CHARS = 12
