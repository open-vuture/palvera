package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R
import java.net.URLDecoder
import java.net.URLEncoder

/** Belongs to one widget, wallpaper and screen shape; what a widget shows stays shared. */
data class WidgetLook(
    /** The clock's face, time and date; only a clock reads it. */
    val clock: ClockSettings = ClockSettings(),
    /** How an information widget lays its figure out; a clock ignores it. */
    val posterType: PosterType = PosterType.Condensed,
    val fonts: WidgetFonts = WidgetFonts(),
    /** Only the parts set differently from [WidgetPart.defaultInk] are stored. */
    val inks: Map<WidgetPart, WidgetInk> = emptyMap(),
    /** A block fills the whole widget; a shadow lies under its glyphs. */
    val background: WidgetBackground = WidgetBackground(),
    /** Where the content stands inside the widget, for every widget. */
    val alignment: ClockAlignment = ClockAlignment.Center,
    /** The line under an information widget's figure ("Battery", the alarm's day); off leaves the figure alone. */
    val showLabels: Boolean = true,
) {
    /** The separator between hours and minutes follows the hours until it is set on its own. */
    fun inkOf(part: WidgetPart): WidgetInk = inks[part]
        ?: if (part == WidgetPart.Separator) inkOf(WidgetPart.Hours) else part.defaultInk

    fun withInk(part: WidgetPart, ink: WidgetInk): WidgetLook = copy(inks = inks + (part to ink))

    fun withFont(role: WidgetFontRole, font: FontChoice): WidgetLook = copy(
        fonts = when (role) {
            WidgetFontRole.Figure -> fonts.copy(figure = font)
            WidgetFontRole.Label -> fonts.copy(label = font)
        },
    )

    /** `key=value` pairs joined by `;`, each value URL-encoded. Stored, so keys never change. */
    fun encode(): String = buildList {
        add("face" to clock.face.name)
        add("scale" to clock.timeScale.toString())
        add("align" to alignment.name)
        add("labels" to showLabels.toString())
        add("hours" to clock.hourFormat.name)
        add("seconds" to clock.showSeconds.toString())
        add("date" to clock.showDate.toString())
        add("preset" to clock.datePreset.name)
        add("pattern" to clock.customDatePattern)
        add("upper" to clock.dateUppercase.toString())
        if (clock.tap.action != GestureAction.None) add("onTap" to clock.tap.encode())
        if (clock.doubleTap.action != GestureAction.None) add("onDoubleTap" to clock.doubleTap.encode())
        add("type" to posterType.name)
        add("figureFont" to fonts.figure.encode())
        add("labelFont" to fonts.label.encode())
        for ((part, ink) in inks) add("ink.${part.name}" to ink.name)
        if (background.style != BackgroundStyle.None) add("bg" to background.encode())
    }.joinToString(";") { (key, value) -> "$key=${URLEncoder.encode(value, UTF_8)}" }

    companion object {
        private const val UTF_8 = "UTF-8"

        /** Whatever cannot be read falls back to the default: one bad field costs that field. */
        fun decode(stored: String): WidgetLook {
            val fields = stored.split(';').mapNotNull { pair ->
                val key = pair.substringBefore('=', missingDelimiterValue = "")
                // A broken escape costs its field, never the layout it is read with.
                val value = runCatching { URLDecoder.decode(pair.substringAfter('='), UTF_8) }.getOrNull()
                if (key.isEmpty() || value == null) null else key to value
            }.toMap()
            val base = WidgetLook()
            val clock = ClockSettings(
                face = enumOrNull<ClockFace>(fields["face"]) ?: base.clock.face,
                timeScale = fields["scale"]?.toFloatOrNull()
                    ?.coerceIn(ClockSettings.MIN_TIME_SCALE, ClockSettings.MAX_TIME_SCALE) ?: base.clock.timeScale,
                hourFormat = enumOrNull<HourFormat>(fields["hours"]) ?: base.clock.hourFormat,
                showSeconds = fields["seconds"]?.toBooleanStrictOrNull() ?: base.clock.showSeconds,
                showDate = fields["date"]?.toBooleanStrictOrNull() ?: base.clock.showDate,
                datePreset = enumOrNull<DatePreset>(fields["preset"]) ?: base.clock.datePreset,
                customDatePattern = fields["pattern"] ?: base.clock.customDatePattern,
                dateUppercase = fields["upper"]?.toBooleanStrictOrNull() ?: base.clock.dateUppercase,
                // Older stores could only open an app on tap, stored under "tap".
                tap = GestureBinding.decode(
                    fields["onTap"],
                    fields["tap"]?.takeIf { it.isNotEmpty() }?.let { GestureBinding(GestureAction.OpenApp, it) } ?: GestureBinding(),
                ),
                doubleTap = GestureBinding.decode(fields["onDoubleTap"], GestureBinding()),
            )
            val inks = fields.mapNotNull { (key, value) ->
                if (!key.startsWith("ink.")) return@mapNotNull null
                val part = enumOrNull<WidgetPart>(key.removePrefix("ink.")) ?: return@mapNotNull null
                val ink = enumOrNull<WidgetInk>(value) ?: return@mapNotNull null
                part to ink
            }.toMap()
            // Older stores had one background per part; the strongest one is kept.
            val legacy = listOfNotNull(fields["bg.Figure"], fields["bg.Label"]).mapNotNull(WidgetBackground::decode)
            val background = fields["bg"]?.let(WidgetBackground::decode)
                ?: legacy.firstOrNull { it.style == BackgroundStyle.Block }
                ?: legacy.firstOrNull { it.style == BackgroundStyle.Shadow }
                ?: base.background
            return WidgetLook(
                clock = clock,
                posterType = enumOrNull<PosterType>(fields["type"]) ?: base.posterType,
                fonts = WidgetFonts(
                    figure = FontChoice.decode(fields["figureFont"], base.fonts.figure),
                    label = FontChoice.decode(fields["labelFont"], base.fonts.label),
                ),
                inks = inks,
                background = background,
                alignment = enumOrNull<ClockAlignment>(fields["align"]) ?: base.alignment,
                showLabels = fields["labels"]?.toBooleanStrictOrNull() ?: base.showLabels,
            )
        }

        private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
            name?.let { stored -> enumValues<E>().firstOrNull { it.name == stored } }
    }
}

/** A clock has the first four parts, every other widget the last two. */
enum class WidgetPart(@StringRes val labelRes: Int, val defaultInk: WidgetInk) {
    Hours(R.string.widget_part_hours, WidgetInk.Accent),
    Minutes(R.string.widget_part_minutes, WidgetInk.Accent),
    /** The colon (or the locale's mark) between hours and minutes; see [WidgetLook.inkOf]. */
    Separator(R.string.widget_part_separator, WidgetInk.Accent),
    Seconds(R.string.widget_part_seconds, WidgetInk.Accent),
    Date(R.string.widget_part_date, WidgetInk.Text),
    Figure(R.string.widget_part_number, WidgetInk.Text),
    Label(R.string.widget_part_text, WidgetInk.Text),
    ;

    companion object {
        val clockTime = listOf(Hours, Separator, Minutes, Seconds)
        val clock = clockTime + Date
        val info = listOf(Figure, Label)
    }
}

/** Roles, never values: Text, Accent and Soft follow the wallpaper; Light and Dark are fixed ends. */
enum class WidgetInk(@StringRes val labelRes: Int) {
    Text(R.string.widget_ink_text),
    Accent(R.string.widget_ink_accent),
    Soft(R.string.widget_ink_soft),
    Light(R.string.widget_ink_light),
    Dark(R.string.widget_ink_dark),
}

/** What a widget placed before looks were per widget looked like, from the old shared settings. */
fun WidgetLook.Companion.fromShared(clock: ClockSettings, type: PosterType, fonts: WidgetFonts): WidgetLook {
    val accent = clock.accent
    val inks = buildMap {
        // The old accent switch coloured either the time, only the minutes, the date, or nothing.
        when (accent) {
            ClockAccent.None -> WidgetPart.clockTime.forEach { put(it, WidgetInk.Text) }
            ClockAccent.Date -> {
                WidgetPart.clockTime.forEach { put(it, WidgetInk.Text) }
                put(WidgetPart.Date, WidgetInk.Accent)
            }
            ClockAccent.Minutes -> if (clock.face.splitsHoursAndMinutes) put(WidgetPart.Hours, WidgetInk.Text)
            ClockAccent.Time -> Unit
        }
    }
    return WidgetLook(clock = clock.copy(accent = ClockAccent.Time), posterType = type, fonts = fonts, inks = inks, alignment = clock.alignment)
}

/** Records without the labels key drew from the left regardless of align; keep that. */
fun WidgetLook.keepingOldAlignment(kind: WidgetKind, stored: String): WidgetLook {
    val isInfoWidget = kind is WidgetKind.Native && kind.widget != NativeWidget.Clock
    val predatesAlignment = stored.split(';').none { it.startsWith("labels=") }
    return if (isInfoWidget && predatesAlignment) copy(alignment = ClockAlignment.Start) else this
}
