package com.openvuture.palvera.launcher.widgets

import android.util.Log
import androidx.annotation.StringRes
import com.openvuture.palvera.R
import com.openvuture.palvera.data.TemperatureUnit
import com.openvuture.palvera.data.WeatherPlace
import com.openvuture.palvera.data.WeatherSettings
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt
import org.json.JSONException
import org.json.JSONObject

data class WeatherReading(
    val temperature: Int,
    val high: Int,
    val low: Int,
    /** WMO weather interpretation code, as Open-Meteo reports it. */
    val code: Int,
    val fetchedAt: Long,
    /** What it was asked for: a reading is only shown under the place and unit it belongs to. */
    val place: WeatherPlace,
    val unit: TemperatureUnit,
) {
    fun matches(settings: WeatherSettings): Boolean = settings.place == place && settings.unit == unit
}

/** A place the geocoder offers while a city is typed: two Springfields differ only in [region]. */
data class PlaceSuggestion(val place: WeatherPlace, val region: String)

/** Open-Meteo (no key, CC BY 4.0). Blocking; failures return null so the widget keeps its reading. */
class WeatherClient {

    /** Places whose name starts like [name], best first; empty when none, null when the geocoder cannot be reached. */
    fun searchPlaces(name: String): List<PlaceSuggestion>? {
        val query = URLEncoder.encode(name.trim(), Charsets.UTF_8.name())
        val json = get("$GEOCODER?name=$query&count=$SUGGESTIONS&language=en&format=json") ?: return null
        // The geocoder leaves "results" out entirely when nothing matches.
        val results = json.optJSONArray("results") ?: return emptyList()
        return try {
            (0 until results.length()).map { index ->
                val result = results.getJSONObject(index)
                PlaceSuggestion(
                    place = WeatherPlace(
                        name = result.getString("name"),
                        latitude = result.getDouble("latitude"),
                        longitude = result.getDouble("longitude"),
                    ),
                    region = listOfNotNull(result.optString("admin1").ifBlank { null }, result.optString("country").ifBlank { null })
                        .distinct()
                        .joinToString(", "),
                )
            }
        } catch (e: JSONException) {
            Log.w(TAG, "geocoder answer for '$name' unreadable", e)
            null
        }
    }

    fun forecast(place: WeatherPlace, unit: TemperatureUnit, now: Long): WeatherReading? {
        val unitParameter = if (unit == TemperatureUnit.Fahrenheit) "&temperature_unit=fahrenheit" else ""
        val url = "$FORECAST?latitude=${place.latitude}&longitude=${place.longitude}" +
            "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min" +
            "&forecast_days=1&timezone=auto$unitParameter"
        val json = get(url) ?: return null
        return try {
            val current = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            WeatherReading(
                temperature = current.getDouble("temperature_2m").roundToInt(),
                high = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
                low = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
                code = current.getInt("weather_code"),
                fetchedAt = now,
                place = place,
                unit = unit,
            )
        } catch (e: JSONException) {
            Log.w(TAG, "forecast answer for ${place.name} unreadable", e)
            null
        }
    }

    private fun get(address: String): JSONObject? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(address).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "HTTP ${connection.responseCode} from $address")
                return null
            }
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (e: IOException) {
            Log.w(TAG, "cannot reach $address", e)
            null
        } catch (e: JSONException) {
            Log.w(TAG, "not JSON from $address", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {
        const val TAG = "WeatherClient"
        const val GEOCODER = "https://geocoding-api.open-meteo.com/v1/search"
        const val FORECAST = "https://api.open-meteo.com/v1/forecast"
        const val TIMEOUT_MS = 10_000
        const val SUGGESTIONS = 6
    }
}

/** The sky in a word or two, from the WMO code (Open-Meteo's table). */
@StringRes
fun skyOf(code: Int): Int = when (code) {
    0 -> R.string.widget_sky_clear
    1 -> R.string.widget_sky_mostly_clear
    2 -> R.string.widget_sky_partly_cloudy
    3 -> R.string.widget_sky_overcast
    45, 48 -> R.string.widget_sky_fog
    51, 53, 55, 56, 57 -> R.string.widget_sky_drizzle
    61, 66, 80 -> R.string.widget_sky_light_rain
    63, 81 -> R.string.widget_sky_rain
    65, 67, 82 -> R.string.widget_sky_heavy_rain
    71, 73, 75, 77, 85, 86 -> R.string.widget_sky_snow
    95, 96, 99 -> R.string.widget_sky_thunderstorm
    else -> R.string.widget_weather
}
