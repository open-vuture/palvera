package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R

/** An [App] widget is another process's view owned by AppWidgetHost; a [Native] one is drawn here. */
sealed interface WidgetKind {

    /** [appWidgetId] is what the platform's host allocated. Meaningless outside this install. */
    data class App(val appWidgetId: Int) : WidgetKind

    data class Native(val widget: NativeWidget) : WidgetKind

    /** `app:5` or `native:Clock`. Stored, so it may not change without a migration. */
    fun encode(): String = when (this) {
        is App -> "$APP_PREFIX$appWidgetId"
        is Native -> "$NATIVE_PREFIX${widget.name}"
    }

    companion object {
        private const val APP_PREFIX = "app:"
        private const val NATIVE_PREFIX = "native:"

        fun decode(stored: String): WidgetKind? = when {
            stored.startsWith(APP_PREFIX) ->
                stored.removePrefix(APP_PREFIX).toIntOrNull()?.let { App(it) }

            stored.startsWith(NATIVE_PREFIX) -> NativeWidget.entries
                .firstOrNull { it.name == stored.removePrefix(NATIVE_PREFIX) }
                ?.let { Native(it) }

            // Legacy stored values are bare app widget ids.
            else -> stored.toIntOrNull()?.let { App(it) }
        }
    }
}

/** Widgets drawn by the launcher itself, so they match its type and colours. */
enum class NativeWidget(
    @StringRes val labelRes: Int,
    /** Arrival size in dp: old ~80dp launcher cells times 80; the board fits it to its fine raster. */
    val defaultWidthDp: Int,
    val defaultHeightDp: Int,
    /** Below this the face or the controls no longer fit; resizing stops here. */
    val minWidthCells: Int,
    val minHeightCells: Int,
) {
    Clock(
        labelRes = R.string.widget_clock,
        defaultWidthDp = 320,
        defaultHeightDp = 160,
        minWidthCells = 2,
        minHeightCells = 1,
    ),
    Weather(
        labelRes = R.string.widget_weather,
        defaultWidthDp = 240,
        defaultHeightDp = 160,
        minWidthCells = 2,
        minHeightCells = 1,
    ),
    Agenda(
        labelRes = R.string.widget_agenda,
        defaultWidthDp = 320,
        defaultHeightDp = 160,
        minWidthCells = 2,
        minHeightCells = 1,
    ),
    Timer(
        labelRes = R.string.widget_timer,
        defaultWidthDp = 160,
        defaultHeightDp = 160,
        minWidthCells = 2,
        minHeightCells = 1,
    ),
    Alarm(
        labelRes = R.string.widget_alarm,
        defaultWidthDp = 160,
        defaultHeightDp = 80,
        minWidthCells = 2,
        minHeightCells = 1,
    ),
    Battery(
        labelRes = R.string.widget_battery,
        defaultWidthDp = 160,
        defaultHeightDp = 80,
        minWidthCells = 2,
        minHeightCells = 1,
    ),
    Countdown(
        labelRes = R.string.widget_countdown,
        defaultWidthDp = 160,
        defaultHeightDp = 160,
        minWidthCells = 2,
        minHeightCells = 1,
    ),

    // "native:MediaPlayer" no longer decodes; layouts holding it drop it on the next read.
}
