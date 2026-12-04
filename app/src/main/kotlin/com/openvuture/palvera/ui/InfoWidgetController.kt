package com.openvuture.palvera.ui

import android.content.Context
import com.openvuture.palvera.R
import com.openvuture.palvera.data.NativeWidget
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.data.Settings
import com.openvuture.palvera.data.TemperatureUnit
import com.openvuture.palvera.data.TimerSettings
import com.openvuture.palvera.data.WeatherPlace
import com.openvuture.palvera.data.WeatherSettings
import com.openvuture.palvera.launcher.widgets.AgendaEvent
import com.openvuture.palvera.launcher.widgets.AgendaSource
import com.openvuture.palvera.launcher.widgets.BatteryState
import com.openvuture.palvera.launcher.widgets.DeviceStatus
import com.openvuture.palvera.launcher.widgets.TimerAlarm
import com.openvuture.palvera.launcher.widgets.PlaceSuggestion
import com.openvuture.palvera.launcher.widgets.WeatherClient
import com.openvuture.palvera.launcher.widgets.WeatherReading
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class InfoFeeds(
    /** Only ever a reading for the place and unit in the settings; see [WeatherReading.matches]. */
    val weather: WeatherReading? = null,
    val agenda: List<AgendaEvent> = emptyList(),
    val calendarAccess: Boolean = false,
    val battery: BatteryState? = null,
    val nextAlarm: Long? = null,
)

/** Feeds info widgets only while home is started and some layout shows them; runs the timer. */
class InfoWidgetController(
    private val context: Context,
    private val store: PalveraStore,
    private val scope: CoroutineScope,
    placedWidgets: Flow<Set<NativeWidget>>,
    private val report: (String) -> Unit,
) {
    private val weatherClient = WeatherClient()
    private val agendaSource = AgendaSource(context)
    private val timerAlarm = TimerAlarm(context)
    private val status = DeviceStatus(context)

    /** One forecast at a time, so an older answer can never land after a newer one. */
    private val weatherRun = Mutex()

    /** Start, stop and re-arm in one order: an alarm laid down from stale state rang a stopped timer. */
    private val timerRun = Mutex()

    private val started = MutableStateFlow(false)

    private val _feeds = MutableStateFlow(InfoFeeds(calendarAccess = agendaSource.hasAccess()))
    val feeds: StateFlow<InfoFeeds> = _feeds.asStateFlow()

    init {
        scope.launch {
            combine(started, placedWidgets.distinctUntilChanged()) { isStarted, placed ->
                if (isStarted) placed else emptySet()
            }.distinctUntilChanged().collectLatest { live -> runFeeds(live) }
        }
    }

    fun onHomeVisible() {
        started.value = true
        scope.launch { rearmTimer() }
    }

    fun onHomeHidden() {
        started.value = false
    }

    /** The calendar permission was answered; read at once if it was granted. */
    fun onCalendarAccessChanged() {
        scope.launch { refreshAgenda() }
    }

    /** Places for what is typed so far; null when the network is down. */
    suspend fun searchCities(name: String): List<PlaceSuggestion>? = withContext(Dispatchers.IO) { weatherClient.searchPlaces(name) }

    fun setPlace(place: WeatherPlace) {
        scope.launch { store.updateSettings { it.withWeather { weather -> weather.copy(place = place) } } }
    }

    fun setUnit(unit: TemperatureUnit) {
        scope.launch { store.updateSettings { it.withWeather { weather -> weather.copy(unit = unit) } } }
    }

    fun startTimer(now: Long) {
        scope.launch {
            timerRun.withLock {
                var endsAt = 0L
                val written = store.updateSettings { settings ->
                    endsAt = now + settings.widgets.info.timer.durationSeconds * MILLIS
                    settings.withTimer { it.copy(endsAt = endsAt) }
                }
                // Schedule only if the write landed, or an alarm rings for a timer nobody sees running.
                if (written) timerAlarm.schedule(endsAt) else report(context.getString(R.string.widget_timer_not_started))
            }
        }
    }

    /** Stops a running timer, or clears one that has run out. */
    fun stopTimer() {
        scope.launch {
            timerRun.withLock {
                store.updateSettings { settings -> settings.withTimer { it.copy(endsAt = null) } }
                timerAlarm.cancel()
            }
        }
    }

    fun setTimerDuration(seconds: Int) {
        scope.launch { store.updateSettings { settings -> settings.withTimer { it.copy(durationSeconds = seconds) } } }
    }

    /** Laid down again: exact alarms may have been allowed meanwhile, and the same alarm replaces itself. */
    private suspend fun rearmTimer() {
        timerRun.withLock {
            store.settings.first().widgets.info.timer.endsAt
                ?.takeIf { it > System.currentTimeMillis() }
                ?.let(timerAlarm::schedule)
        }
    }

    /** Runs what [live] needs until the set changes; collectLatest cancels the previous run. */
    private suspend fun runFeeds(live: Set<NativeWidget>) = coroutineScope {
        if (NativeWidget.Battery in live) {
            launch { status.battery().collect { battery -> _feeds.update { it.copy(battery = battery) } } }
        }
        if (NativeWidget.Alarm in live) {
            launch { status.nextAlarm().collect { alarm -> _feeds.update { it.copy(nextAlarm = alarm) } } }
        }
        if (NativeWidget.Agenda in live) {
            launch {
                while (true) {
                    refreshAgenda()
                    delay(AGENDA_REFRESH_MS)
                }
            }
        }
        if (NativeWidget.Weather in live) {
            launch {
                // A new place or unit is a new forecast at once, then one every half hour.
                store.settings.map { it.widgets.info.weather }.distinctUntilChanged().collectLatest { weather ->
                    while (true) {
                        refreshWeather(weather)
                        delay(WEATHER_MAX_AGE_MS)
                    }
                }
            }
        }
    }

    private suspend fun refreshAgenda() {
        val access = agendaSource.hasAccess()
        val events = withContext(Dispatchers.IO) { agendaSource.upcoming(System.currentTimeMillis()) }
        _feeds.update { it.copy(agenda = events, calendarAccess = access) }
    }

    private suspend fun refreshWeather(weather: WeatherSettings) {
        val place = weather.place ?: return
        weatherRun.withLock {
            val now = System.currentTimeMillis()
            val shown = _feeds.value.weather
            if (shown != null && shown.matches(weather) && now - shown.fetchedAt < WEATHER_MAX_AGE_MS) return
            val reading = withContext(Dispatchers.IO) { weatherClient.forecast(place, weather.unit, now) }
            when {
                // A failed refresh keeps the last reading, but only one for this place and unit.
                reading != null -> _feeds.update { it.copy(weather = reading) }
                shown != null && !shown.matches(weather) -> _feeds.update { it.copy(weather = null) }
            }
        }
    }

    private companion object {
        const val WEATHER_MAX_AGE_MS = 30 * 60 * 1000L
        const val AGENDA_REFRESH_MS = 5 * 60 * 1000L
        const val MILLIS = 1000L
    }
}

private fun Settings.withWeather(change: (WeatherSettings) -> WeatherSettings) =
    copy(widgets = widgets.copy(info = widgets.info.copy(weather = change(widgets.info.weather))))

private fun Settings.withTimer(change: (TimerSettings) -> TimerSettings) =
    copy(widgets = widgets.copy(info = widgets.info.copy(timer = change(widgets.info.timer))))
