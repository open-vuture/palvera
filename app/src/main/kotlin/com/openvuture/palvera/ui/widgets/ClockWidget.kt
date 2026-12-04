package com.openvuture.palvera.ui.widgets

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.openvuture.palvera.R
import com.openvuture.palvera.data.ClockSettings
import com.openvuture.palvera.data.DateSource
import com.openvuture.palvera.data.MINUTE_PATTERN
import com.openvuture.palvera.data.WidgetPart
import com.openvuture.palvera.data.dateSource
import com.openvuture.palvera.data.hourPattern
import com.openvuture.palvera.data.timeSkeleton
import com.openvuture.palvera.ui.theme.fontFamilyOf
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** Drawn by the launcher so the clock matches it; formatting here, layout in ClockFaces.kt. */
@Composable
fun ClockWidget(
    settings: ClockSettings,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    onDoubleTap: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val systemIs24Hour = DateFormat.is24HourFormat(context)

    val formats = remember(locale, systemIs24Hour, settings) {
        ClockFormats.of(settings, locale, systemIs24Hour)
    }

    // A preview shows the shared preview time and runs no ticker of its own.
    val previewAt = LocalPreviewTime.current
    // Only the tick writes here; keyed on preview time so a preview advances without a ticker.
    val texts = remember(formats, settings.dateUppercase, locale, previewAt) {
        mutableStateOf(formats.textsAt(previewAt ?: LocalDateTime.now(), settings.dateUppercase, locale))
    }
    if (previewAt == null) TickInto(texts, formats, settings, locale)

    val fonts = LocalWidgetFonts.current

    val sizingSample = remember(formats, settings.dateUppercase, locale) {
        formats.widestTexts(settings.dateUppercase, locale)
    }
    val font = fontFamilyOf(fonts.figure)
    val render = ClockRender(
        texts = texts,
        sizingSample = sizingSample,
        font = font,
        glyphs = rememberGlyphInk(font, sizingSample.time + sizingSample.seconds),
        labelFont = fontFamilyOf(fonts.label),
        // Each part in the colour this clock set it to; see `WidgetLook.inks`.
        hoursColor = inkOf(WidgetPart.Hours),
        separatorColor = inkOf(WidgetPart.Separator),
        minutesColor = inkOf(WidgetPart.Minutes),
        secondsColor = inkOf(WidgetPart.Seconds),
        dateColor = inkOf(WidgetPart.Date),
        alignment = LocalWidgetLook.current.alignment,
        scale = settings.timeScale,
    )

    // No ripple on the bare wallpaper; a shared tap so a double tap still reaches home.
    val tappable = if ((onTap == null && onDoubleTap == null) || previewAt != null) {
        modifier
    } else {
        modifier.sharedTap(label = stringResource(R.string.widget_clock_open), onTap = onTap, onDoubleTap = onDoubleTap)
    }

    ClockFaceContent(face = settings.face, render = render, modifier = tappable)
}

/** Owns the tick coroutine outside any scope a tick would invalidate. */
@Composable
private fun TickInto(
    texts: MutableState<ClockTexts>,
    formats: ClockFormats,
    settings: ClockSettings,
    locale: Locale,
) {
    LaunchedEffect(formats, settings.showSeconds, settings.dateUppercase, locale) {
        while (true) {
            texts.value = formats.textsAt(LocalDateTime.now(), settings.dateUppercase, locale)
            delay(millisUntilNext(settings.showSeconds))
        }
    }
}

/** The formatters one set of settings needs, built once rather than per tick. */
private class ClockFormats(
    /** The time split into its parts, for the faces that write it as one string. */
    val timeRuns: TimeRuns,
    val time: DateTimeFormatter,
    val hours: DateTimeFormatter,
    val minutes: DateTimeFormatter,
    val date: DateTimeFormatter?,
    /** Whether the faces that draw each part on a line of its own draw the seconds too. */
    val seconds: Boolean,
) {
    companion object {
        /** Skeletons let the locale decide; a custom pattern is used exactly as written. */
        fun of(settings: ClockSettings, locale: Locale, systemIs24Hour: Boolean): ClockFormats {
            fun fromSkeleton(skeleton: String) = DateTimeFormatter.ofPattern(
                DateFormat.getBestDateTimePattern(locale, skeleton),
                locale,
            )

            val timePattern = DateFormat.getBestDateTimePattern(locale, settings.timeSkeleton(systemIs24Hour))
            return ClockFormats(
                timeRuns = TimeRuns(timePattern, locale),
                time = DateTimeFormatter.ofPattern(timePattern, locale),
                // Literal patterns: see hourPattern for what the platform does to a lone field.
                hours = DateTimeFormatter.ofPattern(settings.hourPattern(systemIs24Hour), locale),
                minutes = DateTimeFormatter.ofPattern(MINUTE_PATTERN, locale),
                date = when (val source = settings.dateSource()) {
                    is DateSource.Skeleton -> fromSkeleton(source.skeleton)
                    is DateSource.Pattern -> DateTimeFormatter.ofPattern(source.pattern, locale)
                    DateSource.None -> null
                },
                seconds = settings.showSeconds,
            )
        }

        /** Fixed reference instant, or the clock resizes as the shown time's width changes. */
        private val WIDEST_INSTANT: LocalDateTime = LocalDateTime.of(2000, 12, 22, 23, 58, 59)
    }

    fun textsAt(now: LocalDateTime, uppercase: Boolean, locale: Locale) = ClockTexts(
        time = now.format(time),
        timeParts = timeRuns.format(now),
        hours = now.format(hours),
        minutes = now.format(minutes),
        seconds = if (seconds) now.format(SECONDS) else "",
        date = date?.let { format ->
            now.format(format).let { if (uppercase) it.uppercase(locale) else it }
        },
    )

    /** Every string at its widest, for each face to measure against the one it draws. */
    fun widestTexts(uppercase: Boolean, locale: Locale): ClockTexts =
        textsAt(WIDEST_INSTANT, uppercase, locale)
}

private val SECONDS: DateTimeFormatter = DateTimeFormatter.ofPattern("ss")

/** Sleeps to the next minute (or second when opted in) instead of waking constantly. */
internal fun millisUntilNext(perSecond: Boolean): Long {
    val now = ZonedDateTime.now(ZoneId.systemDefault())
    val next = if (perSecond) {
        now.plusSeconds(1).withNano(0)
    } else {
        now.plusMinutes(1).withSecond(0).withNano(0)
    }
    // Never busy-loop, however the clock is adjusted underneath us.
    return Duration.between(now, next).toMillis().coerceAtLeast(MINIMUM_TICK_MS)
}

private const val MINIMUM_TICK_MS = 50L
