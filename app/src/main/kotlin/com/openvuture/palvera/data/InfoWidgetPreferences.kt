package com.openvuture.palvera.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.LocalDate

private val defaultInfo = InfoWidgetSettings()

internal fun Preferences.readInfoWidgets() = InfoWidgetSettings(
    type = this[POSTER_TYPE]?.let { name -> PosterType.entries.firstOrNull { it.name == name } } ?: defaultInfo.type,
    weather = WeatherSettings(
        place = readPlace(),
        unit = this[WEATHER_UNIT]?.let { name -> TemperatureUnit.entries.firstOrNull { it.name == name } }
            ?: defaultInfo.weather.unit,
    ),
    timer = TimerSettings(
        durationSeconds = (this[TIMER_SECONDS] ?: defaultInfo.timer.durationSeconds)
            .coerceIn(TimerSettings.MIN_SECONDS, TimerSettings.MAX_SECONDS),
        endsAt = this[TIMER_ENDS_AT]?.takeIf { it > 0 },
    ),
    countdown = CountdownSettings(
        title = this[COUNTDOWN_TITLE].orEmpty(),
        date = this[COUNTDOWN_DATE]?.let { LocalDate.ofEpochDay(it) },
    ),
)

internal fun MutablePreferences.writeInfoWidgets(info: InfoWidgetSettings) {
    this[POSTER_TYPE] = info.type.name
    val place = info.weather.place
    if (place == null) {
        remove(WEATHER_PLACE)
        remove(WEATHER_LATITUDE)
        remove(WEATHER_LONGITUDE)
    } else {
        this[WEATHER_PLACE] = place.name
        this[WEATHER_LATITUDE] = place.latitude
        this[WEATHER_LONGITUDE] = place.longitude
    }
    this[WEATHER_UNIT] = info.weather.unit.name
    this[TIMER_SECONDS] = info.timer.durationSeconds
    this[TIMER_ENDS_AT] = info.timer.endsAt ?: 0L
    this[COUNTDOWN_TITLE] = info.countdown.title
    info.countdown.date?.let { this[COUNTDOWN_DATE] = it.toEpochDay() } ?: remove(COUNTDOWN_DATE)
}

internal fun Preferences.readWidgetFonts(): WidgetFontBook {
    // A user-chosen legacy clock font becomes the numbers font; the old System default is ignored.
    val legacyClock = this[CLOCK_FONT]?.let { FontChoice.decode(it, WidgetFonts().figure) }
        ?.takeIf { it != FontChoice.Default }
    val fallback = WidgetFonts(figure = legacyClock ?: WidgetFonts().figure)
    return WidgetFontBook(
        default = WidgetFontBook.decodePair(this[WIDGET_FONTS_DEFAULT], fallback),
        byWall = WidgetFontBook.decodeWalls(this[WIDGET_FONTS_WALLS]),
    )
}

/** Fonts of pictures no longer in the library are dropped on the way. */
internal fun MutablePreferences.writeWidgetFonts(book: WidgetFontBook, wallpaper: WallpaperSettings) {
    val kept = book.keepingOnly(wallpaper.entries.mapTo(mutableSetOf()) { it.id })
    this[WIDGET_FONTS_DEFAULT] = WidgetFontBook.encodePair(kept.default)
    this[WIDGET_FONTS_WALLS] = WidgetFontBook.encodeWalls(kept.byWall)
    remove(CLOCK_FONT)
}

private fun Preferences.readPlace(): WeatherPlace? {
    val name = this[WEATHER_PLACE]?.ifEmpty { null } ?: return null
    val latitude = this[WEATHER_LATITUDE] ?: return null
    val longitude = this[WEATHER_LONGITUDE] ?: return null
    return WeatherPlace(name, latitude, longitude)
}

private val POSTER_TYPE = stringPreferencesKey("info_widget_type")
private val WEATHER_PLACE = stringPreferencesKey("weather_place")
private val WEATHER_LATITUDE = doublePreferencesKey("weather_latitude")
private val WEATHER_LONGITUDE = doublePreferencesKey("weather_longitude")
private val WEATHER_UNIT = stringPreferencesKey("weather_unit")
private val TIMER_SECONDS = intPreferencesKey("timer_seconds")
private val TIMER_ENDS_AT = longPreferencesKey("timer_ends_at")
private val COUNTDOWN_TITLE = stringPreferencesKey("countdown_title")
private val COUNTDOWN_DATE = longPreferencesKey("countdown_date")
private val WIDGET_FONTS_DEFAULT = stringPreferencesKey("widget_fonts_default")
private val WIDGET_FONTS_WALLS = stringPreferencesKey("widget_fonts_walls")
