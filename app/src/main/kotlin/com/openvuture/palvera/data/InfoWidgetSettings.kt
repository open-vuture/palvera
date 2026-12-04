package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R
import java.time.LocalDate

/** How info widgets lay out their figure; the typeface comes from the wallpaper's widget font. */
enum class PosterType(@StringRes val labelRes: Int) {
    /** The figure inside the widget, its labels under it, as the stacked poster clock. */
    Condensed(R.string.widget_poster_type_condensed),
}

enum class TemperatureUnit(@StringRes val labelRes: Int, val symbol: String) {
    Celsius(R.string.widget_unit_celsius, "°"),
    Fahrenheit(R.string.widget_unit_fahrenheit, "°F"),
}

/** A place the user typed, found once by name; the coordinates are what the forecast is asked for. */
data class WeatherPlace(val name: String, val latitude: Double, val longitude: Double)

data class WeatherSettings(
    val place: WeatherPlace? = null,
    val unit: TemperatureUnit = TemperatureUnit.Celsius,
)

data class TimerSettings(
    val durationSeconds: Int = DEFAULT_SECONDS,
    /** When the running timer ends, in epoch milliseconds; null while it is stopped. */
    val endsAt: Long? = null,
) {
    init {
        require(durationSeconds in MIN_SECONDS..MAX_SECONDS) { "timer duration out of range: $durationSeconds" }
    }

    val isRunning: Boolean get() = endsAt != null

    companion object {
        const val MIN_SECONDS = 60
        const val MAX_SECONDS = 3 * 60 * 60
        const val DEFAULT_SECONDS = 10 * 60
    }
}

data class CountdownSettings(
    val title: String = "",
    /** Null until a date was picked; the widget then asks for one. */
    val date: LocalDate? = null,
)

fun Settings.withInfo(change: (InfoWidgetSettings) -> InfoWidgetSettings): Settings =
    copy(widgets = widgets.copy(info = change(widgets.info)))

data class InfoWidgetSettings(
    val type: PosterType = PosterType.Condensed,
    val weather: WeatherSettings = WeatherSettings(),
    val timer: TimerSettings = TimerSettings(),
    val countdown: CountdownSettings = CountdownSettings(),
)
