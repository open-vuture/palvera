package com.openvuture.palvera.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.openvuture.palvera.launcher.AppCustomizations
import com.openvuture.palvera.launcher.home.LayoutBook
import com.openvuture.palvera.launcher.home.withoutAppWidgets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore by preferencesDataStore(
    name = "palvera",
    produceMigrations = { listOf(
        settingsMigration(),
        homeLayoutMigration(),
        homeIconsToFavouritesMigration(),
        layoutsPerWallpaperMigration(),
        orientationSplitMigration(),
        widgetLooksMigration(),
    ) },
)

/** Layout, per-app customisations and settings in one store; mapping lives in SettingsPreferences.kt. */
class PalveraStore(private val context: Context) {

    private val preferences: Flow<Preferences> = context.dataStore.data
        .catch { cause ->
            // Truncated file from a crash mid-write: start from defaults rather than refuse to start.
            if (cause is IOException) {
                Log.w(TAG, "cannot read stored preferences, starting from defaults", cause)
                emit(emptyPreferences())
            } else {
                throw cause
            }
        }

    /** Every home screen: the default and one per wallpaper, each with a grid per screen shape. */
    val layoutBook: Flow<LayoutBook> = preferences.map(::readLayoutBook).orOnWrongType("home layout", LayoutBook())

    val customizations: Flow<AppCustomizations> =
        preferences.map { AppCustomizations.decode(it[CUSTOMIZATIONS] ?: emptySet()) }.orOnWrongType("customisations", AppCustomizations())

    val settings: Flow<Settings> = preferences.map { it.toSettings() }.orOnWrongType("settings", Settings())

    /** A wrongly typed stored value throws on every read; show defaults so a reset can repair it. */
    private fun <T> Flow<T>.orOnWrongType(what: String, fallback: T): Flow<T> = catch { cause ->
        if (cause !is ClassCastException) throw cause
        Log.w(TAG, "a stored $what value has the wrong type, showing defaults", cause)
        emit(fallback)
    }

    /** Transform runs inside one serialised edit, so two quick edits cannot undo each other. */
    suspend fun updateLayoutBook(transform: (LayoutBook) -> LayoutBook) = write("home layout") {
        it.writeLayoutBook(transform(readLayoutBook(it)))
    }

    suspend fun updateCustomizations(transform: (AppCustomizations) -> AppCustomizations) =
        write("customisations") {
            it[CUSTOMIZATIONS] = transform(AppCustomizations.decode(it[CUSTOMIZATIONS] ?: emptySet())).encode()
        }

    suspend fun saveSettings(settings: Settings) = write("settings") { it.putSettings(settings) }

    /** Like [updateLayoutBook]: the change applies to what is stored, inside one edit. */
    suspend fun updateSettings(transform: (Settings) -> Settings) = write("settings") {
        it.putSettings(transform(it.toSettings()))
    }

    suspend fun exportSettings(appVersion: String): String = SettingsBackup.encode(preferences.first(), appVersion)

    /** Replaces settings from a backup; returns widget ids to release, null if lost; throws on type mismatch. */
    suspend fun importSettings(backup: BackupSettings): Set<Int>? {
        requireImportable(backup)
        return replacingLayouts("imported settings") { with(SettingsBackup) { it.replaceWith(backup) } }
    }

    /** Throws [IllegalArgumentException] when [backup] would put a value of another type under a stored key. */
    suspend fun requireImportable(backup: BackupSettings) = SettingsBackup.requireTypesMatch(backup.values, preferences.first())

    /** Every setting back to a fresh install's, this phone's wallpaper library kept; returns as [importSettings]. */
    suspend fun resetSettings(): Set<Int>? = replacingLayouts("reset") { with(SettingsBackup) { it.resetToDefaults() } }

    suspend fun forgetUploadedFont(id: String): Boolean = write("settings without font $id") { stored ->
        stored.asMap().entries.toList().forEach { (key, value) ->
            val cleared = UploadedFontReferences.cleared(value, id) ?: return@forEach
            @Suppress("UNCHECKED_CAST")
            stored[key as Preferences.Key<Any>] = cleared
        }
    }

    /** Drops other apps' widgets from imported layouts: their ids belong to this phone's widget host. */
    private suspend fun replacingLayouts(what: String, change: (MutablePreferences) -> Unit): Set<Int>? {
        var held = emptySet<Int>()
        val written = write(what) {
            held = readLayoutBook(it).appWidgetIds()
            change(it)
            it.writeLayoutBook(readLayoutBook(it).withoutAppWidgets())
        }
        return held.takeIf { written }
    }

    /** False when the write was lost, so a caller does not report a change that never landed. */
    private suspend fun write(what: String, block: (MutablePreferences) -> Unit): Boolean = try {
        context.dataStore.edit(block)
        true
    } catch (e: IOException) {
        // Losing one write is survivable; crashing the home screen is not.
        Log.w(TAG, "cannot persist $what", e)
        false
    }

    private companion object {
        const val TAG = "PalveraStore"

        val CUSTOMIZATIONS = stringSetPreferencesKey("app_customizations")
    }
}
