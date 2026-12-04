package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R

/** One large-figure font and one small-text font per wallpaper, so the widgets read as one piece. */
data class WidgetFonts(
    val figure: FontChoice = DefaultFonts.numbers,
    val label: FontChoice = DefaultFonts.text,
)

enum class WidgetFontRole(@StringRes val labelRes: Int) {
    Figure(R.string.widget_font_role_numbers),
    Label(R.string.widget_font_role_text),
}

/** Widget fonts per library entry id; [default] for walls Palvera did not put up. */
data class WidgetFontBook(
    val default: WidgetFonts = WidgetFonts(),
    val byWall: Map<String, WidgetFonts> = emptyMap(),
) {
    /** [wallId] is the picture on the wall, or null for the default. */
    fun fontsFor(wallId: String?): WidgetFonts = wallId?.let(byWall::get) ?: default

    fun with(wallId: String?, role: WidgetFontRole, font: FontChoice): WidgetFontBook {
        val changed = fontsFor(wallId).let {
            when (role) {
                WidgetFontRole.Figure -> it.copy(figure = font)
                WidgetFontRole.Label -> it.copy(label = font)
            }
        }
        return if (wallId == null) copy(default = changed) else copy(byWall = byWall + (wallId to changed))
    }

    fun keepingOnly(wallIds: Set<String>): WidgetFontBook = copy(byWall = byWall.filterKeys { it in wallIds })

    companion object {
        /** `figure\tlabel`, each as [FontChoice.encode] writes it. */
        fun encodePair(fonts: WidgetFonts): String = "${fonts.figure.encode()}$FIELD${fonts.label.encode()}"

        fun decodePair(stored: String?, fallback: WidgetFonts): WidgetFonts {
            val fields = stored?.split(FIELD) ?: return fallback
            if (fields.size != 2) return fallback
            return WidgetFonts(
                figure = FontChoice.decode(fields[0], fallback.figure),
                label = FontChoice.decode(fields[1], fallback.label),
            )
        }

        /** One line per wallpaper, `id\tfigure\tlabel`; an id never holds a tab or a line break. */
        fun encodeWalls(byWall: Map<String, WidgetFonts>): String =
            byWall.entries.joinToString(LINE) { (id, fonts) -> "$id$FIELD${encodePair(fonts)}" }

        fun decodeWalls(stored: String?): Map<String, WidgetFonts> =
            stored.orEmpty().split(LINE).mapNotNull { line ->
                val id = line.substringBefore(FIELD, missingDelimiterValue = "")
                if (id.isEmpty()) return@mapNotNull null
                id to decodePair(line.substringAfter(FIELD), WidgetFonts())
            }.toMap()

        private const val FIELD = "\t"
        private const val LINE = "\n"
    }
}
