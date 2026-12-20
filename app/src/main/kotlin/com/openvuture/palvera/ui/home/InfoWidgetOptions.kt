package com.openvuture.palvera.ui.home

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.CountdownSettings
import com.openvuture.palvera.data.InfoWidgetSettings
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.TemperatureUnit
import com.openvuture.palvera.data.WeatherPlace
import com.openvuture.palvera.launcher.widgets.PlaceSuggestion
import com.openvuture.palvera.ui.settings.NavigationRow
import com.openvuture.palvera.ui.settings.PopoutChoice
import com.openvuture.palvera.ui.settings.SettingsGroup
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class InfoEditorActions(
    /** Places for the text typed so far; null when the network is down. */
    val searchCity: suspend (String) -> List<PlaceSuggestion>?,
    val onPlace: (WeatherPlace) -> Unit,
    val onUnit: (TemperatureUnit) -> Unit,
    val onTimerSeconds: (Int) -> Unit,
    val onCountdown: (CountdownSettings) -> Unit,
)

@Composable
fun InfoDataGroup(widget: NativeWidget, settings: InfoWidgetSettings, actions: InfoEditorActions) {
    when (widget) {
        NativeWidget.Weather -> SettingsGroup(title = stringResource(R.string.widget_section_city_unit)) {
            PlacePopoutRow(
                title = stringResource(R.string.widget_weather_city),
                value = settings.weather.place?.name.orEmpty(),
                placeholder = stringResource(R.string.widget_weather_city_hint),
                search = actions.searchCity,
                onPick = actions.onPlace,
            )
            PopoutChoice(
                title = stringResource(R.string.widget_weather_unit),
                options = TemperatureUnit.entries,
                selected = settings.weather.unit,
                labelOf = { stringResource(it.labelRes) },
                onSelect = actions.onUnit,
            )
        }
        // One row: a heading over it would only repeat its name.
        NativeWidget.Timer -> SettingsGroup {
            val minutes = settings.timer.durationSeconds / SECONDS_PER_MINUTE
            PopoutChoice(
                title = stringResource(R.string.widget_timer_duration),
                options = (TIMER_MINUTES + minutes).distinct().sorted(),
                selected = minutes,
                labelOf = { stringResource(R.string.widget_timer_minutes, it) },
                onSelect = { actions.onTimerSeconds(it * SECONDS_PER_MINUTE) },
            )
        }
        NativeWidget.Countdown -> SettingsGroup(title = stringResource(R.string.widget_section_title_date)) {
            CountdownRows(settings.countdown, actions.onCountdown)
        }
        else -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountdownRows(countdown: CountdownSettings, onChange: (CountdownSettings) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    TextPopoutRow(
        title = stringResource(R.string.widget_countdown_title),
        value = countdown.title,
        placeholder = stringResource(R.string.widget_countdown_title_hint),
        onSave = { onChange(countdown.copy(title = it.trim())) },
    )
    NavigationRow(
        title = stringResource(R.string.widget_countdown_date),
        value = countdown.date?.format(DateTimeFormatter.ofPattern("d MMMM yyyy")) ?: stringResource(R.string.widget_countdown_pick),
        onClick = { picking = true },
    )
    if (picking) {
        // The picker counts in UTC midnights; the date it means is that UTC day.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (countdown.date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    picking = false
                    state.selectedDateMillis?.let { millis ->
                        onChange(countdown.copy(date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()))
                    }
                }) { Text(stringResource(R.string.widget_countdown_set)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.common_cancel)) } },
        ) { DatePicker(state = state) }
    }
}

private const val SECONDS_PER_MINUTE = 60

/** The durations offered, one minute to three hours (the range the timer allows). */
internal val TIMER_MINUTES = listOf(1, 2, 3, 5, 10, 15, 20, 25, 30, 45, 60, 90, 120, 180)
