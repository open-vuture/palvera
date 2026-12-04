package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R
import kotlin.math.roundToInt

/** What stands behind one part of a widget (numbers or text); parts may want different things. */
enum class BackgroundStyle(@StringRes val labelRes: Int) {
    None(R.string.widget_background_none),
    /** A full shape behind the part, in its colour and opacity, optionally frosting the wallpaper. */
    Block(R.string.widget_background_block),
    /** A dull, offset shadow that grounds the glyphs. */
    Shadow(R.string.widget_background_shadow),
    /** A line round every glyph, numbers and text alike, in its colour. */
    Border(R.string.widget_background_border),
}

data class WidgetBackground(
    val style: BackgroundStyle = BackgroundStyle.None,
    /** Null until the user picks one: every style then starts dark, so it grounds the part. */
    val ink: WidgetInk? = null,
    /** Block only: 1 is opaque. */
    val opacity: Float = DEFAULT_OPACITY,
    /** Block only: how strongly the wallpaper behind it is blurred, 0 (clear) to 1. */
    val blur: Float = 0f,
) {
    init {
        require(opacity in MIN_OPACITY..1f) { "background opacity out of range: $opacity" }
        require(blur in 0f..1f) { "background blur out of range: $blur" }
    }

    val inkOrDefault: WidgetInk get() = ink ?: WidgetInk.Dark

    /** `style,ink,opacity,blur`; the ink is empty while unset. Stored, so the order never changes. */
    fun encode(): String = listOf(style.name, ink?.name.orEmpty(), percent(opacity), percent(blur)).joinToString(",")

    companion object {
        const val MIN_OPACITY = 0.1f
        private const val DEFAULT_OPACITY = 0.6f
        private const val PERCENT = 100f

        /** Null for anything unreadable: one bad value costs that part's background. */
        fun decode(stored: String): WidgetBackground? {
            val fields = stored.split(',')
            if (fields.size != 4) return null
            val style = BackgroundStyle.entries.firstOrNull { it.name == fields[0] } ?: return null
            val ink = fields[1].takeIf { it.isNotEmpty() }?.let { name -> WidgetInk.entries.firstOrNull { it.name == name } }
            val opacity = fields[2].toIntOrNull()?.div(PERCENT)?.coerceIn(MIN_OPACITY, 1f) ?: return null
            val blur = fields[3].toIntOrNull()?.div(PERCENT)?.coerceIn(0f, 1f) ?: return null
            return WidgetBackground(style, ink, opacity, blur)
        }

        private fun percent(share: Float): String = (share * PERCENT).roundToInt().toString()
    }
}
