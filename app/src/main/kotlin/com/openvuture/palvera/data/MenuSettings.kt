package com.openvuture.palvera.data

import androidx.annotation.StringRes
import com.openvuture.palvera.R

/** Corner button and its menu: the only way to an app, since the home screen holds only widgets. */
data class MenuSettings(
    val glyph: MenuGlyph = MenuGlyph.Default,
    /** Component key of the app whose icon the button shows. Only read for [MenuGlyph.App]. */
    val glyphAppKey: String? = null,
    /** A Lucide icon's name. Only read for [MenuGlyph.Lucide]. */
    val glyphLucide: String = DEFAULT_LUCIDE,
    /** Top to bottom, as the column is drawn. Every function appears exactly once. */
    val entries: List<MenuEntry> = MenuFunction.entries.map { MenuEntry(it, enabled = true) },
    /** Component keys, in the order they are drawn: left to right, the bottom row last. */
    val favourites: List<String> = emptyList(),
    val buttonShape: ButtonShape = ButtonShape.Block,
    /** Hides the corner button; a long press on empty space then opens the menu. */
    val hideButton: Boolean = false,
) {
    /** Settings is always shown: it is the one way into settings, since edit mode dropped its own button. */
    val visibleFunctions: List<MenuFunction> get() = entries.filter { it.enabled || it.function == MenuFunction.Settings }.map { it.function }

    companion object {
        /** Upright column count; no row count, `CornerMenu` measures the rows the apps need. */
        const val APP_COLUMNS = 5
    }
}

/** Corner button glyph; a stored old preset reads as its Lucide twin via [presetAsLucide]. */
enum class MenuGlyph(@StringRes val labelRes: Int) {
    /** The Palvera blossom, the button on a fresh install. */
    Default(R.string.menu_glyph_default),

    App(R.string.menu_glyph_app),

    Lucide(R.string.menu_glyph_lucide),

    /** An SVG the user imported; the file itself lives in the app (`MenuGlyphController`). */
    Svg(R.string.menu_glyph_svg),
}

/** The Lucide icon preselected for [MenuGlyph.Lucide]. */
const val DEFAULT_LUCIDE = "chevrons-up"

/** The Lucide icon a glyph of the old fixed set is drawn as now; null for anything else. */
fun presetAsLucide(storedName: String): String? = when (storedName) {
    // The dots were the default, written by every save, so they mostly stand for "never chosen".
    "Dots" -> DEFAULT_LUCIDE
    "Grid" -> "layout-grid"
    "Plus" -> "plus"
    "Lines" -> "menu"
    "Star" -> "star"
    else -> null
}

/** The corner button's outline: the global 4dp block, or a circle. */
enum class ButtonShape(@StringRes val labelRes: Int) {
    Block(R.string.menu_button_shape_block),
    Round(R.string.menu_button_shape_round),
}

enum class MenuFunction(@StringRes val labelRes: Int) {
    Settings(R.string.menu_function_settings),
    Wallpaper(R.string.menu_function_wallpaper),
    EditHome(R.string.menu_function_edit),
    AppsAndSearch(R.string.menu_function_search),
}

data class MenuEntry(val function: MenuFunction, val enabled: Boolean)

/** Edge alphabet quick launcher: on by default at the cost of that edge's swipes, hidden until touched. */
data class AlphabetSettings(
    val enabled: Boolean = true,
    val alwaysVisible: Boolean = false,
    val iconSize: AlphabetIconSize = AlphabetIconSize.Medium,
    /** Named like the drawer's spacing; here it is the air between rows. */
    val spacing: DrawerSpacing = DrawerSpacing.Normal,
)

enum class AlphabetIconSize(@StringRes val labelRes: Int) {
    Small(R.string.alphabet_icon_small),
    Medium(R.string.alphabet_icon_medium),
    Large(R.string.alphabet_icon_large),
}

/** Pure edits of the favourites list, so the settings screen and the app menu agree. */
object Favourites {
    fun pin(list: List<String>, key: String): List<String> = if (key in list) list else list + key

    fun unpin(list: List<String>, key: String): List<String> = list - key

    /** One line per key: a key never holds a line break, and a set would lose the order. */
    fun encode(list: List<String>): String = list.joinToString("\n")

    fun decode(stored: String?): List<String> =
        stored.orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}

/** The menu's entries in a stored order, with every function present exactly once. */
object MenuEntries {
    /** `Name:1,Name:0`. Unknown names are dropped and missing functions appended, enabled. */
    fun decode(stored: String?): List<MenuEntry> {
        val read = stored.orEmpty().split(',').mapNotNull { part ->
            val (name, flag) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            val function = MenuFunction.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
            MenuEntry(function, flag != "0")
        }.distinctBy { it.function }
        val missing = MenuFunction.entries.filter { f -> read.none { it.function == f } }
        return read + missing.map { MenuEntry(it, enabled = true) }
    }

    fun encode(entries: List<MenuEntry>): String =
        entries.joinToString(",") { "${it.function.name}:${if (it.enabled) 1 else 0}" }
}
