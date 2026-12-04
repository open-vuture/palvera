package com.openvuture.palvera.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupSettings(val formatVersion: Int, val values: Map<Preferences.Key<*>, Any>)

/** Stores every value with its type, so an import writes back exactly what was exported. */
object SettingsBackup {

    const val FORMAT = "palvera-settings"
    const val FORMAT_VERSION = 2
    const val FIRST_VERSION_WITH_FILES = 2

    /** What this phone's wallpaper manager last reported, and a running timer: never exported nor replaced. */
    val NEVER_EXPORTED = setOf(
        "wallpaper_home_id",
        "wallpaper_home_entry",
        "wallpaper_last_changed",
        "timer_ends_at",
    )

    /** The wallpaper library: travels in a version 2 file; kept by a reset and by a version 1 import. */
    val LIBRARY_KEYS = setOf(
        "wallpaper_entries",
        "wallpaper_current",
        "wallpaper_landscape",
    )

    /** A reset keeps these so defaults are not migrated as if they were an old store. */
    private val MIGRATION_MARKS = setOf(
        "schema_version",
        "home_layouts_per_wallpaper",
        "widget_looks_per_widget",
        "home_layouts_orientation_split",
    )

    fun encode(stored: Preferences, appVersion: String): String {
        val values = JSONObject()
        stored.asMap().filterKeys { it.name !in NEVER_EXPORTED }.forEach { (key, value) ->
            values.put(key.name, typed(value) ?: return@forEach)
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("formatVersion", FORMAT_VERSION)
            .put("appVersion", appVersion)
            .put("values", values)
            .toString(2)
    }

    /** Throws IllegalArgumentException for non-backups or newer files; unknown keys are dropped. */
    fun decode(text: String): BackupSettings = try {
        val root = JSONObject(text)
        require(root.optString("format") == FORMAT) { "not a Palvera settings file" }
        val version = root.optInt("formatVersion")
        require(version in 1..FORMAT_VERSION) { "format version $version is not one of 1..$FORMAT_VERSION" }
        val values = root.getJSONObject("values")
        val dropped = keptOnImport(version)
        val decoded = values.keys().asSequence()
            .filter { it !in dropped }
            .associate { name -> untyped(name, values.getJSONObject(name)) }
        BackupSettings(version, decoded)
    } catch (e: JSONException) {
        throw IllegalArgumentException("not a readable settings file", e)
    }

    fun keptOnImport(formatVersion: Int): Set<String> =
        if (formatVersion >= FIRST_VERSION_WITH_FILES) NEVER_EXPORTED else NEVER_EXPORTED + LIBRARY_KEYS

    val KEPT_ON_RESET: Set<String> get() = NEVER_EXPORTED + LIBRARY_KEYS + MIGRATION_MARKS

    /** A type mismatch would make every settings read throw; keys not stored here pass. */
    fun requireTypesMatch(values: Map<Preferences.Key<*>, Any>, stored: Preferences) {
        val storedByName = stored.asMap().mapKeys { it.key.name }
        values.forEach { (key, value) ->
            val here = storedByName[key.name] ?: return@forEach
            require(kindOf(here) == kindOf(value)) { "${key.name} is ${kindOf(value)} in the file, ${kindOf(here)} here" }
        }
    }

    private fun kindOf(value: Any): String = when (value) {
        is Set<*> -> "stringSet"
        else -> value::class.simpleName.orEmpty()
    }

    fun MutablePreferences.replaceWith(backup: BackupSettings) {
        clearAllBut(keptOnImport(backup.formatVersion))
        backup.values.forEach { (key, value) -> putUntyped(key, value) }
    }

    fun MutablePreferences.resetToDefaults() = clearAllBut(KEPT_ON_RESET)

    private fun MutablePreferences.clearAllBut(kept: Set<String>) {
        asMap().keys.filter { it.name !in kept }.forEach { remove(it) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun MutablePreferences.putUntyped(key: Preferences.Key<*>, value: Any) {
        set(key as Preferences.Key<Any>, value)
    }

    private fun typed(value: Any): JSONObject? {
        val (type, json) = when (value) {
            is Boolean -> "boolean" to value
            is Int -> "int" to value
            is Long -> "long" to value
            // JSON has no NaN or infinity; such a value is left out and falls back to its default.
            is Float -> if (value.isFinite()) "float" to value.toDouble() else return null
            is Double -> if (value.isFinite()) "double" to value else return null
            is String -> "string" to value
            is Set<*> -> "stringSet" to JSONArray(value.filterIsInstance<String>())
            else -> return null
        }
        return JSONObject().put("type", type).put("value", json)
    }

    private fun untyped(name: String, entry: JSONObject): Pair<Preferences.Key<*>, Any> =
        // Pair spelled out: DataStore's own `to` on a key makes a Preferences.Pair.
        when (val type = entry.getString("type")) {
            "boolean" -> Pair(booleanPreferencesKey(name), entry.getBoolean("value"))
            "int" -> Pair(intPreferencesKey(name), entry.getInt("value"))
            "long" -> Pair(longPreferencesKey(name), entry.getLong("value"))
            "float" -> Pair(floatPreferencesKey(name), entry.getDouble("value").toFloat())
            "double" -> Pair(doublePreferencesKey(name), entry.getDouble("value"))
            "string" -> Pair(stringPreferencesKey(name), entry.getString("value"))
            "stringSet" -> entry.getJSONArray("value").let { array ->
                Pair(stringSetPreferencesKey(name), (0 until array.length()).map(array::getString).toSet())
            }
            else -> throw IllegalArgumentException("unknown value type '$type' for $name")
        }
}
