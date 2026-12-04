package com.openvuture.palvera.data

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.openvuture.palvera.launcher.home.HomeGrid
import com.openvuture.palvera.launcher.home.HomeLayouts
import com.openvuture.palvera.launcher.home.LegacyLayout
import com.openvuture.palvera.launcher.home.LegacyOrder
import com.openvuture.palvera.launcher.home.ScreenForm

internal fun readHomeLayouts(prefs: Preferences): HomeLayouts = HomeLayouts(
    ScreenForm.entries.mapNotNull { form -> HomeGrid.decode(prefs[gridKey(form)])?.let { form to it } }.toMap(),
)

internal fun MutablePreferences.writeHomeLayouts(layouts: HomeLayouts) {
    for (form in ScreenForm.entries) {
        val grid = layouts.grids[form]
        if (grid == null) remove(gridKey(form)) else this[gridKey(form)] = grid.encode()
    }
}

/** Must run inside the caller's single edit so old keys are only deleted with the new layout. */
internal fun MutablePreferences.migrateLegacyLayoutIn(): Boolean {
    val alreadyNew = ScreenForm.entries.any { this[gridKey(it)] != null }
    val homeless = mutableListOf<String>()
    val converted = if (alreadyNew) emptyMap() else fromOrders(homeless) ?: fromPresets(homeless)
    if (converted.isNotEmpty()) writeHomeLayouts(HomeLayouts(converted))
    // In the same edit: home holds widgets only now, and the icons go to the corner menu.
    moveHomeIconsToFavourites(homeless)

    LEGACY_KEYS.forEach { remove(it) }
    return converted.isNotEmpty()
}

/** Per-shape orders if stored, else the shared order as the narrow portrait grid; null when none. */
private fun MutablePreferences.fromOrders(homeless: MutableList<String>): Map<ScreenForm, HomeGrid>? {
    val shared = this[ORDER_SHARED]
    val perForm = ScreenForm.entries.mapNotNull { form -> this[orderKey(form)]?.let { form to LegacyOrder.decode(it) } }
    if (shared == null && perForm.isEmpty()) return null

    if (this[ORDER_MODE] == PER_FORM && perForm.isNotEmpty()) {
        return perForm.associate { (form, order) -> form to order.convert(form).also { homeless += it.second }.first.inQuarters() }
    }
    val order = LegacyOrder.decode(shared)
    if (order.items.all { it == null }) return emptyMap()
    return mapOf(ScreenForm.NarrowPortrait to order.convert(ScreenForm.NarrowPortrait).also { homeless += it.second }.first.inQuarters())
}

/** The old orders convert to whole cells; every older layout is kept in quarters until the board scales it. */
private fun HomeGrid.inQuarters(): HomeGrid = scaledBy(HomeGrid.LEGACY_SUBDIVISION)

private fun MutablePreferences.fromPresets(homeless: MutableList<String>): Map<ScreenForm, HomeGrid> {
    val order = LegacyLayout.convert(this[PRESET], this[PRESET_FREE], this[PRESET_RAIL], this[PRESET_WIDGETS])
        ?: return emptyMap()
    return mapOf(ScreenForm.NarrowPortrait to order.convert(ScreenForm.NarrowPortrait).also { homeless += it.second }.first.inQuarters())
}

/** Runs before the first read; a failed write fails DataStore open rather than losing old keys. */
internal fun homeLayoutMigration(): DataMigration<Preferences> = object : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = LEGACY_KEYS.any { it in currentData }

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply { migrateLegacyLayoutIn() }

    override suspend fun cleanUp() = Unit
}

private fun gridKey(form: ScreenForm) = stringPreferencesKey("home_grid_${form.storageKey}")

private const val PER_FORM = "PerForm"
private val ORDER_MODE = stringPreferencesKey("home_layout_mode")
private val ORDER_SHARED = stringPreferencesKey("home_arrangement_shared")
private fun orderKey(form: ScreenForm) = stringPreferencesKey("home_arrangement_${form.storageKey}")

private val PRESET = stringPreferencesKey("home_preset")
private val PRESET_FREE = stringSetPreferencesKey("home_icons")
private val PRESET_RAIL = stringSetPreferencesKey("rail_icons")
private val PRESET_WIDGETS = stringSetPreferencesKey("widgets")

private val LEGACY_KEYS: List<Preferences.Key<*>> = listOf(
    ORDER_MODE, ORDER_SHARED,
    PRESET, PRESET_FREE, PRESET_RAIL, PRESET_WIDGETS,
    booleanPreferencesKey("rail_on_right"),
    intPreferencesKey("rail_slots"),
    floatPreferencesKey("rail_background"),
    floatPreferencesKey("widget_background"),
    intPreferencesKey("column_override"),
) + ScreenForm.entries.map(::orderKey)
