package com.openvuture.palvera.data

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.openvuture.palvera.launcher.home.extractIcons

private val defaultMenu = MenuSettings()
private val defaultAlphabet = AlphabetSettings()

internal fun Preferences.readMenu() = MenuSettings(
    glyph = this[MENU_GLYPH]?.let { name ->
        MenuGlyph.entries.firstOrNull { it.name == name } ?: presetAsLucide(name)?.let { MenuGlyph.Lucide }
    } ?: defaultMenu.glyph,
    glyphAppKey = this[MENU_GLYPH_APP]?.ifEmpty { null },
    // A glyph of the old fixed set comes back as the Lucide icon that looks like it.
    glyphLucide = this[MENU_GLYPH]?.let(::presetAsLucide) ?: this[MENU_GLYPH_LUCIDE]?.ifEmpty { null } ?: defaultMenu.glyphLucide,
    entries = this[MENU_ENTRIES]?.let(MenuEntries::decode) ?: defaultMenu.entries,
    favourites = Favourites.decode(this[MENU_FAVOURITES]),
    buttonShape = this[MENU_BUTTON_SHAPE]?.let { name -> ButtonShape.entries.firstOrNull { it.name == name } }
        ?: defaultMenu.buttonShape,
    // The former alphabet-strip switch; what it left visible carries over.
    hideButton = this[MENU_HIDE_BUTTON]
        ?: (this[ALPHABET_HIDES_MENU] == true && this[ALPHABET_ENABLED] == true),
)

internal fun MutablePreferences.writeMenu(menu: MenuSettings) {
    this[MENU_GLYPH] = menu.glyph.name
    this[MENU_GLYPH_APP] = menu.glyphAppKey.orEmpty()
    this[MENU_GLYPH_LUCIDE] = menu.glyphLucide
    this[MENU_ENTRIES] = MenuEntries.encode(menu.entries)
    this[MENU_FAVOURITES] = Favourites.encode(menu.favourites)
    // The old row count is not read any more; dropped on the next write.
    remove(LEGACY_MENU_APP_ROWS)
    this[MENU_BUTTON_SHAPE] = menu.buttonShape.name
    this[MENU_HIDE_BUTTON] = menu.hideButton
}

internal fun Preferences.readAlphabet() = AlphabetSettings(
    enabled = this[ALPHABET_ENABLED] ?: defaultAlphabet.enabled,
    alwaysVisible = this[ALPHABET_ALWAYS_VISIBLE] ?: defaultAlphabet.alwaysVisible,
    iconSize = AlphabetIconSize.entries.firstOrNull { it.name == this[ALPHABET_ICON_SIZE] } ?: defaultAlphabet.iconSize,
    spacing = DrawerSpacing.entries.firstOrNull { it.name == this[ALPHABET_SPACING] } ?: defaultAlphabet.spacing,
)

internal fun MutablePreferences.writeAlphabet(alphabet: AlphabetSettings) {
    this[ALPHABET_ENABLED] = alphabet.enabled
    this[ALPHABET_ALWAYS_VISIBLE] = alphabet.alwaysVisible
    this[ALPHABET_ICON_SIZE] = alphabet.iconSize.name
    this[ALPHABET_SPACING] = alphabet.spacing.name
    remove(ALPHABET_HIDES_MENU)
}

/** Runs as a DataMigration so it lands before the first read; home icons become menu favourites. */
internal fun homeIconsToFavouritesMigration(): DataMigration<Preferences> = object : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) =
        readHomeLayouts(currentData).extractIcons().first.isNotEmpty()

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply { moveHomeIconsToFavourites() }

    override suspend fun cleanUp() = Unit
}

/** Grid icons, then [homeless], appended after existing favourites. */
internal fun MutablePreferences.moveHomeIconsToFavourites(homeless: List<String> = emptyList()) {
    val (icons, withoutIcons) = readHomeLayouts(this).extractIcons()
    if (icons.isEmpty() && homeless.isEmpty()) return
    val favourites = (icons + homeless).fold(Favourites.decode(this[MENU_FAVOURITES]), Favourites::pin)
    this[MENU_FAVOURITES] = Favourites.encode(favourites)
    writeHomeLayouts(withoutIcons)
}

private val MENU_GLYPH = stringPreferencesKey("menu_glyph")
private val MENU_GLYPH_APP = stringPreferencesKey("menu_glyph_app")
private val MENU_ENTRIES = stringPreferencesKey("menu_entries")
private val MENU_FAVOURITES = stringPreferencesKey("menu_favourites")
private val LEGACY_MENU_APP_ROWS = intPreferencesKey("menu_app_rows")
private val MENU_GLYPH_LUCIDE = stringPreferencesKey("menu_glyph_lucide")
private val MENU_BUTTON_SHAPE = stringPreferencesKey("menu_button_shape")
private val MENU_HIDE_BUTTON = booleanPreferencesKey("menu_hide_button")

internal val ALPHABET_ENABLED = booleanPreferencesKey("alphabet_enabled")
private val ALPHABET_ALWAYS_VISIBLE = booleanPreferencesKey("alphabet_always_visible")
private val ALPHABET_ICON_SIZE = stringPreferencesKey("alphabet_icon_size")
private val ALPHABET_SPACING = stringPreferencesKey("alphabet_spacing")
private val ALPHABET_HIDES_MENU = booleanPreferencesKey("alphabet_hides_menu_button")
