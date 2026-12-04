package com.openvuture.palvera.data

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeItem
import com.openvuture.palvera.launcher.home.HomeLayouts
import com.openvuture.palvera.launcher.home.LayoutBook
import com.openvuture.palvera.launcher.home.ScreenForm

/** Default layout keeps home_grid_<form>; per wallpaper is home_grid_w_<entry>_<form>. */
internal fun readLayoutBook(prefs: Preferences): LayoutBook {
    val byWallpaper = mutableMapOf<String, MutableMap<ScreenForm, HomeGrid>>()
    for ((key, value) in prefs.asMap()) {
        val name = key.name
        if (!name.startsWith(WALLPAPER_PREFIX)) continue
        val rest = name.removePrefix(WALLPAPER_PREFIX)
        val split = rest.indexOf('_')
        if (split <= 0) continue
        val form = ScreenForm.entries.firstOrNull { it.storageKey == rest.substring(split + 1) } ?: continue
        val grid = HomeGrid.decode(value as? String) ?: continue
        byWallpaper.getOrPut(rest.substring(0, split)) { mutableMapOf() }[form] = grid
    }
    return LayoutBook(readHomeLayouts(prefs), byWallpaper.mapValues { (_, grids) -> HomeLayouts(grids) })
}

internal fun MutablePreferences.writeLayoutBook(book: LayoutBook) {
    writeHomeLayouts(book.default)
    // Every stored wallpaper key goes first, so a forgotten picture leaves nothing behind.
    asMap().keys.filter { it.name.startsWith(WALLPAPER_PREFIX) }.forEach { remove(it) }
    for ((entryId, layouts) in book.byWallpaper) {
        for ((form, grid) in layouts.grids) this[wallpaperGridKey(entryId, form)] = grid.encode()
    }
}

/** The old layout becomes default and current wallpaper's layout, so nothing moves. */
internal fun layoutsPerWallpaperMigration(): DataMigration<Preferences> = object : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = currentData[PER_WALLPAPER_DONE] != true

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply { migrateToLayoutsPerWallpaper() }

    override suspend fun cleanUp() = Unit
}

internal fun MutablePreferences.migrateToLayoutsPerWallpaper() {
    val book = readLayoutBook(this)
    val onHome = toSettings().wallpaper.homeEntryId
    if (onHome != null && onHome !in book.byWallpaper) {
        writeLayoutBook(book.copy(byWallpaper = book.byWallpaper + (onHome to book.default)))
    }
    this[PER_WALLPAPER_DONE] = true
}

/** A shape only shown as a seed of the other orientation is stored as its own grid. */
internal fun orientationSplitMigration(): DataMigration<Preferences> = object : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = currentData[ORIENTATION_SPLIT_DONE] != true

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            val book = readLayoutBook(this)
            writeLayoutBook(
                book.copy(
                    default = book.default.withFormerSeedsStored(),
                    byWallpaper = book.byWallpaper.mapValues { (_, layouts) -> layouts.withFormerSeedsStored() },
                ),
            )
            this[ORIENTATION_SPLIT_DONE] = true
        }

    override suspend fun cleanUp() = Unit
}

/** Each native widget without its own look takes what it showed before, in one edit. */
internal fun widgetLooksMigration(): DataMigration<Preferences> = object : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = currentData[WIDGET_LOOKS_DONE] != true

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            val shared = toSettings().widgets
            fun lookFor(wallId: String?) = WidgetLook.fromShared(shared.clock, shared.info.type, shared.fonts.fontsFor(wallId))
            val book = readLayoutBook(this)
            writeLayoutBook(
                book.copy(
                    default = book.default.withLooks(lookFor(null)),
                    byWallpaper = book.byWallpaper.mapValues { (id, layouts) -> layouts.withLooks(lookFor(id)) },
                ),
            )
            this[WIDGET_LOOKS_DONE] = true
        }

    override suspend fun cleanUp() = Unit
}

private fun HomeLayouts.withLooks(look: WidgetLook): HomeLayouts = updateAll { grid ->
    grid.copy(
        items = grid.items.map { placed ->
            val widget = placed.item as? HomeItem.Widget
            if (widget == null || widget.kind !is WidgetKind.Native || widget.look != null) placed else placed.copy(item = widget.copy(look = look))
        },
    )
}

private const val WALLPAPER_PREFIX = "home_grid_w_"
private fun wallpaperGridKey(entryId: String, form: ScreenForm) =
    stringPreferencesKey("$WALLPAPER_PREFIX${entryId}_${form.storageKey}")

private val PER_WALLPAPER_DONE = booleanPreferencesKey("home_layouts_per_wallpaper")
private val WIDGET_LOOKS_DONE = booleanPreferencesKey("widget_looks_per_widget")
private val ORIENTATION_SPLIT_DONE = booleanPreferencesKey("home_layouts_orientation_split")
