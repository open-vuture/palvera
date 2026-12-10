package com.openvuture.palvera.data

import android.content.Context

interface UpdateCheckState {
    var isEnabled: Boolean
    var lastCheckMs: Long

    /** The newest version GitHub named at the last check, or null. */
    var latestVersion: String?

    /** Where that version's APK lies and its SHA-256, both null when the release named none. */
    var latestApkUrl: String?
    var latestApkSha256: String?

    /** The installed version at the last check; another one now means an update came in some other way. */
    var checkedWithVersion: String?

    /** "Later" on this version: its note does not come back, the next version's does. */
    var dismissedVersion: String?
}

/** Kept apart from [Settings], like [FirstStartStore]: a backup from another phone must not carry its check times. */
class UpdateCheckStore(context: Context) : UpdateCheckState {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override var isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    override var lastCheckMs: Long
        get() = prefs.getLong(KEY_LAST_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CHECK, value).apply()

    override var latestVersion: String?
        get() = prefs.getString(KEY_LATEST, null)
        set(value) = prefs.edit().putString(KEY_LATEST, value).apply()

    override var latestApkUrl: String?
        get() = prefs.getString(KEY_APK_URL, null)
        set(value) = prefs.edit().putString(KEY_APK_URL, value).apply()

    override var latestApkSha256: String?
        get() = prefs.getString(KEY_APK_SHA256, null)
        set(value) = prefs.edit().putString(KEY_APK_SHA256, value).apply()

    override var checkedWithVersion: String?
        get() = prefs.getString(KEY_CHECKED_WITH, null)
        set(value) = prefs.edit().putString(KEY_CHECKED_WITH, value).apply()

    override var dismissedVersion: String?
        get() = prefs.getString(KEY_DISMISSED, null)
        set(value) = prefs.edit().putString(KEY_DISMISSED, value).apply()

    private companion object {
        const val FILE = "update_check"
        const val KEY_ENABLED = "enabled"
        const val KEY_LAST_CHECK = "last_check_ms"
        const val KEY_LATEST = "latest_version"
        const val KEY_DISMISSED = "dismissed_version"
        const val KEY_APK_URL = "latest_apk_url"
        const val KEY_CHECKED_WITH = "checked_with_version"
        const val KEY_APK_SHA256 = "latest_apk_sha256"
    }
}
