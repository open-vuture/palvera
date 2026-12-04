package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How the launcher's own clock is drawn; skeletons stay here so the locale keeps its field order. */
data class ClockSettings(
    val face: ClockFace = ClockFace.Stacked,
    /** Only ever shrinks: scaling past the fit drew a clock taller than its widget and cut it off. */
    val timeScale: Float = DEFAULT_TIME_SCALE,
    val alignment: ClockAlignment = ClockAlignment.Center,
    val hourFormat: HourFormat = HourFormat.FollowSystem,
    val showSeconds: Boolean = false,
    val showDate: Boolean = true,
    val datePreset: DatePreset = DatePreset.FullWeekday,
    /** Only read when [datePreset] is [DatePreset.Custom]. Junk falls back, it never throws. */
    val customDatePattern: String = "",
    val dateUppercase: Boolean = false,
    /** Defaults to Time: a white clock on wallpaper colours looks like the colour failed to arrive. */
    val accent: ClockAccent = ClockAccent.Time,
    /** Tap does nothing by default: clock apps differ per device and a wrong guess is worse than quiet. */
    val tap: GestureBinding = GestureBinding(),
    /** While set, the clock takes the double tap from the home screen. */
    val doubleTap: GestureBinding = GestureBinding(),
) {
    init {
        require(timeScale in MIN_TIME_SCALE..MAX_TIME_SCALE) {
            "timeScale out of range: $timeScale"
        }
    }

    companion object {
        const val MIN_TIME_SCALE = 0.4f

        /** Full is full: at 100% the clock is as large as the widget can hold it. */
        const val MAX_TIME_SCALE = 1f
        const val DEFAULT_TIME_SCALE = 1f
    }
}

enum class ClockFace(@StringRes val labelRes: Int) {
    Stacked(R.string.widget_clock_face_stacked),
    Split(R.string.widget_clock_face_split),
    Inline(R.string.widget_clock_face_inline),
    TimeOnly(R.string.widget_clock_face_time_only),
    VerticalDigits(R.string.widget_clock_face_vertical),

    /** Hours over minutes in a tall condensed face, filling the widget like a poster. */
    PosterStack(R.string.widget_clock_face_poster),

}

/** The poster faces bring their own typeface; the font setting means nothing to them. */
val ClockFace.isPoster: Boolean
    get() = this == ClockFace.PosterStack

/** Faces with hours and minutes in separate elements; only these can colour the minutes alone. */
val ClockFace.splitsHoursAndMinutes: Boolean
    get() = this == ClockFace.Split || this == ClockFace.VerticalDigits || isPoster

/** Whether the face has anywhere to put a date, whatever [ClockSettings.showDate] says. */
val ClockFace.hasDate: Boolean
    get() = this != ClockFace.TimeOnly && this != ClockFace.VerticalDigits

/** Eight platform and seven bundled typefaces; bundled ones are SIL OFL 1.1, see tools/fetch-fonts.sh. */
enum class ClockFont(@StringRes val labelRes: Int, val bundled: Boolean = false) {
    System(R.string.settings_font_system),
    SystemLight(R.string.settings_font_system_light),
    SystemThin(R.string.settings_font_system_thin),
    SystemCondensed(R.string.settings_font_system_condensed),
    SystemMedium(R.string.settings_font_system_medium),
    SystemBlack(R.string.settings_font_system_heavy),
    SystemSerif(R.string.settings_font_system_serif),
    SystemMono(R.string.settings_font_system_mono),
    BagelFatOne(R.string.settings_font_bagel_fat_one, bundled = true),
    SpaceMono(R.string.settings_font_space_mono, bundled = true),
    Fraunces(R.string.settings_font_fraunces, bundled = true),

    Syne(R.string.settings_font_syne, bundled = true),

    /** Round like Bagel Fat One but light enough for running text. */
    Comfortaa(R.string.settings_font_comfortaa, bundled = true),

    /** Art Deco capitals like the logo's, one stroke width, no hairlines: the default heading and number face. */
    Federo(R.string.settings_font_federo, bundled = true),

    /** Plain, slightly squared curves: the default text face. */
    Barlow(R.string.settings_font_barlow, bundled = true),
}

/** Where a widget's content stands across it; every widget has it, not only the clock. */
enum class ClockAlignment(@StringRes val labelRes: Int) {
    Start(R.string.widget_align_start),
    Center(R.string.widget_align_center),
    End(R.string.widget_align_end),
}

/** Labels stay one or two words because they sit in a segmented control. */
enum class HourFormat(@StringRes val shortRes: Int) {
    FollowSystem(R.string.widget_hour_format_auto),
    TwentyFour(R.string.widget_hour_format_24),
    Twelve(R.string.widget_hour_format_12),
}

/** Which part of the clock is drawn in the wallpaper's own colour. */
enum class ClockAccent(@StringRes val shortRes: Int) {
    None(R.string.widget_clock_accent_off),
    Time(R.string.widget_clock_accent_time),
    Date(R.string.widget_clock_accent_date),

    /** Falls back to [Time] on a face that does not separate them. */
    Minutes(R.string.widget_clock_accent_minutes),
}

/** Skeletons, not patterns, so the platform picks the locale's order; settings show today's date. */
enum class DatePreset(val skeleton: String?) {
    FullWeekday("EEEEdMMMM"),
    ShortWeekday("EEEdMMM"),
    DayMonth("dMMMM"),
    DayMonthYear("dMMMMy"),
    Numeric("ddMMyyyy"),
    WeekdayOnly("EEEE"),

    /** No skeleton: the user writes the pattern out and the settings field validates it. */
    Custom(null),
}

/** Skeleton, user pattern or nothing; decided here so it stays unit testable. */
sealed interface DateSource {
    data class Skeleton(val skeleton: String) : DateSource
    data class Pattern(val pattern: String) : DateSource
    data object None : DateSource
}

/** An unparseable custom pattern falls back to the default preset: it is invalid while being typed. */
fun ClockSettings.dateSource(): DateSource {
    if (!showDate || !face.hasDate) return DateSource.None

    if (datePreset != DatePreset.Custom) {
        return DateSource.Skeleton(datePreset.skeleton ?: DatePreset.FullWeekday.skeleton!!)
    }

    return if (isValidDatePattern(customDatePattern)) {
        DateSource.Pattern(customDatePattern)
    } else {
        DateSource.Skeleton(DatePreset.FullWeekday.skeleton!!)
    }
}

/** The complaint about [pattern], or null when java.time can format with it; ofPattern is the judge. */
fun datePatternError(pattern: String): DatePatternError? {
    if (pattern.isBlank()) return DatePatternError.Empty

    return try {
        DateTimeFormatter.ofPattern(pattern, Locale.ROOT)
        null
    } catch (e: IllegalArgumentException) {
        DatePatternError.Invalid(e.message)
    }
}

/** Why a pattern was refused; [Invalid.detail] is the platform's English-only message. */
sealed interface DatePatternError {
    data object Empty : DatePatternError

    data class Invalid(val detail: String?) : DatePatternError
}

fun isValidDatePattern(pattern: String): Boolean = datePatternError(pattern) == null

/** Time skeleton from the system 24-hour setting; the platform places the am/pm marker for `h`. */
fun ClockSettings.timeSkeleton(systemIs24Hour: Boolean): String {
    val hour = if (uses24Hour(systemIs24Hour)) "H" else "h"
    return if (showSeconds) "${hour}ms" else "${hour}m"
}

/** Literal pattern: getBestDateTimePattern adds am/pm and narrows mm for a lone hour block. */
fun ClockSettings.hourPattern(systemIs24Hour: Boolean): String =
    if (uses24Hour(systemIs24Hour)) "HH" else "hh"

/** Always two digits: a single `9` under a two-digit hour reads as a mistake. */
const val MINUTE_PATTERN = "mm"

fun ClockSettings.uses24Hour(systemIs24Hour: Boolean): Boolean = when (hourFormat) {
    HourFormat.FollowSystem -> systemIs24Hour
    HourFormat.TwentyFour -> true
    HourFormat.Twelve -> false
}
