package com.openvuture.palvera.ui.widgets

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.InfoWidgetSettings
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.PosterType
import com.openvuture.palvera.launcher.widgets.skyOf
import com.openvuture.palvera.ui.InfoFeeds
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.delay

/** What a tap on an information widget does; only the activity can start anything. */
class InfoWidgetActions(
    val onTimerTap: () -> Unit = {},
    val onAgendaTap: () -> Unit = {},
    val onAlarmTap: () -> Unit = {},
    val onBatteryTap: () -> Unit = {},
)

/** The feeds, handed down like [LocalWidgetSettings]: the wall places widgets without knowing them. */
val LocalInfoFeeds = staticCompositionLocalOf { InfoFeeds() }
val LocalInfoWidgetActions = staticCompositionLocalOf { InfoWidgetActions() }

/** The figure and labels of one information widget; every case reads plainly what it shows. */
@Composable
internal fun InfoWidget(
    widget: NativeWidget,
    settings: InfoWidgetSettings,
    type: PosterType,
    editing: Boolean,
    modifier: Modifier = Modifier,
) {
    val feeds = LocalInfoFeeds.current
    val actions = LocalInfoWidgetActions.current
    val now = rememberNow(ticking = widget == NativeWidget.Timer && settings.timer.isRunning)
    val locale = Locale.getDefault()
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)

    val (figure, labels) = when (widget) {
        NativeWidget.Weather -> weatherFace(settings, feeds)
        NativeWidget.Agenda -> agendaFace(feeds, now, locale, is24Hour)
        NativeWidget.Timer -> timerFace(settings, now)
        NativeWidget.Alarm -> alarmFace(feeds, locale, is24Hour)
        NativeWidget.Battery -> batteryFace(feeds)
        NativeWidget.Countdown -> countdownFace(settings, now)
        NativeWidget.Clock -> error("the clock is drawn by ClockWidget")
    }
    // While editing, a tap belongs to the wall: it selects the widget for its editor.
    val onTap = when (widget) {
        NativeWidget.Timer -> actions.onTimerTap
        NativeWidget.Agenda -> actions.onAgendaTap
        NativeWidget.Alarm -> actions.onAlarmTap
        NativeWidget.Battery -> actions.onBatteryTap
        else -> null
    }?.takeIf { !editing && LocalPreviewTime.current == null }
    val tapLabel = stringResource(R.string.widget_open, stringResource(widget.labelRes))
    val tappable = onTap?.let { modifier.sharedTap(label = tapLabel, onTap = it) } ?: modifier

    PosterFigure(figure, labels, type, posterInk(), tappable)
}

/** Epoch milliseconds, once per second while [ticking], else once a minute. */
@Composable
private fun rememberNow(ticking: Boolean): Long {
    val previewAt = LocalPreviewTime.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    if (previewAt == null) {
        LaunchedEffect(ticking) {
            while (true) {
                now = System.currentTimeMillis()
                val step = if (ticking) SECOND_MS else MINUTE_MS
                delay(step - now % step)
            }
        }
    }
    return previewAt?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: now
}

/** The figure, or null when there is nothing to show yet, and the label lines. */
private typealias Face = Pair<String?, List<String>>

@Composable
private fun weatherFace(settings: InfoWidgetSettings, feeds: InfoFeeds): Face {
    val place = settings.weather.place
        ?: return EMPTY to listOf(stringResource(R.string.widget_weather), stringResource(R.string.widget_weather_no_city))
    val reading = feeds.weather?.takeIf { it.matches(settings.weather) }
        ?: return EMPTY to listOf(place.name, stringResource(R.string.widget_weather_loading))
    val symbol = settings.weather.unit.symbol
    return "${reading.temperature}$symbol" to listOf(
        stringResource(R.string.widget_weather_sky_at, stringResource(skyOf(reading.code)), place.name),
        stringResource(R.string.widget_weather_range, "${reading.low}$symbol", "${reading.high}$symbol"),
    )
}

@Composable
private fun agendaFace(feeds: InfoFeeds, now: Long, locale: Locale, is24Hour: Boolean): Face {
    val agenda = stringResource(R.string.widget_agenda)
    if (!feeds.calendarAccess) return EMPTY to listOf(agenda, stringResource(R.string.widget_agenda_allow))
    val next = feeds.agenda.firstOrNull() ?: return EMPTY to listOf(agenda, stringResource(R.string.widget_agenda_empty))
    val tomorrow = stringResource(R.string.widget_agenda_tomorrow)
    val todayLabel = stringResource(R.string.widget_agenda_today)
    val zone = ZoneId.systemDefault()
    val begin = Instant.ofEpochMilli(next.begin).atZone(zone)
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val day = when (val date = next.day ?: begin.toLocalDate()) {
        today -> null
        today.plusDays(1) -> tomorrow
        else -> date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
    }
    val allDay = next.day != null
    val figure = if (allDay) day ?: todayLabel else begin.format(timeFormat(is24Hour, locale))
    val first = listOfNotNull(day.takeIf { !allDay }, next.title).joinToString(", ")
    val later = feeds.agenda.drop(1).take(1).map { it.title }
    return figure to listOf(first) + later
}

@Composable
private fun timerFace(settings: InfoWidgetSettings, now: Long): Face {
    val timer = settings.timer
    val name = stringResource(R.string.widget_timer)
    val endsAt = timer.endsAt
        ?: return clockOf(timer.durationSeconds * SECOND_MS) to listOf(name, stringResource(R.string.widget_timer_tap_start))
    val left = endsAt - now
    if (left <= 0) return "0:00" to listOf(name, stringResource(R.string.widget_timer_done))
    // Rounded up: a timer showing 0:00 while still running reads as broken.
    return clockOf(left + SECOND_MS - 1) to listOf(name, stringResource(R.string.widget_timer_tap_stop))
}

@Composable
private fun alarmFace(feeds: InfoFeeds, locale: Locale, is24Hour: Boolean): Face {
    val at = feeds.nextAlarm
        ?: return EMPTY to listOf(stringResource(R.string.widget_alarm), stringResource(R.string.widget_alarm_none))
    val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    return time.format(timeFormat(is24Hour, locale)) to listOf(time.dayOfWeek.getDisplayName(TextStyle.FULL, locale))
}

@Composable
private fun batteryFace(feeds: InfoFeeds): Face {
    val name = stringResource(R.string.widget_battery)
    val battery = feeds.battery ?: return EMPTY to listOf(name)
    return "${battery.percent}%" to listOf(if (battery.charging) stringResource(R.string.widget_battery_charging) else name)
}

@Composable
private fun countdownFace(settings: InfoWidgetSettings, now: Long): Face {
    val countdown = settings.countdown
    val date = countdown.date
        ?: return EMPTY to listOf(stringResource(R.string.widget_countdown), stringResource(R.string.widget_countdown_no_date))
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val days = ChronoUnit.DAYS.between(today, date)
    val title = countdown.title.ifBlank { date.format(DateTimeFormatter.ofPattern("d MMMM")) }
    return when {
        days > 0 -> "$days" to listOf(pluralStringResource(R.plurals.widget_countdown_days_to, days.toInt(), title))
        days == 0L -> "0" to listOf(stringResource(R.string.widget_countdown_today, title))
        else -> "${-days}" to listOf(pluralStringResource(R.plurals.widget_countdown_days_since, (-days).toInt(), title))
    }
}

private fun timeFormat(is24Hour: Boolean, locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)

/** `m:ss` under an hour, `h:mm:ss` above. */
private fun clockOf(millis: Long): String {
    val total = millis / SECOND_MS
    val hours = total / 3600
    val minutes = total / 60 % 60
    val seconds = total % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** Nothing to show yet: the widget says so in its labels alone; a dash drew as a bare block. */
private val EMPTY: String? = null
private const val SECOND_MS = 1000L
private const val MINUTE_MS = 60_000L
