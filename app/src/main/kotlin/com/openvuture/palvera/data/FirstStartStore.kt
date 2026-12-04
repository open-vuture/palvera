package com.openvuture.palvera.data

import android.content.Context

/** Kept apart from [Settings]: a backup or reset must not decide whether a phone sees first start. */
class FirstStartStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun read(): FirstStartRecord = FirstStartRecord(
        tourDone = if (prefs.contains(KEY_TOUR_DONE)) prefs.getBoolean(KEY_TOUR_DONE, false) else null,
        lastSeenVersion = prefs.getInt(KEY_LAST_SEEN_VERSION, 0),
        progress = prefs.getString(KEY_PROGRESS, null),
    )

    /** The card on screen, so a relaunch in the middle (Android restarts a new home app) resumes there. */
    fun saveProgress(progress: String?) {
        prefs.edit().putString(KEY_PROGRESS, progress).apply()
    }

    fun markTourDone() {
        prefs.edit().putBoolean(KEY_TOUR_DONE, true).apply()
    }

    fun markVersionSeen(versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_SEEN_VERSION, versionCode).apply()
    }

    private companion object {
        const val FILE = "first_start"
        const val KEY_TOUR_DONE = "tour_done"
        const val KEY_LAST_SEEN_VERSION = "last_seen_version"
        const val KEY_PROGRESS = "progress"
    }
}

/** [tourDone] is null when this build never ran before (fresh install, or update from pre-tour). */
data class FirstStartRecord(val tourDone: Boolean?, val lastSeenVersion: Int, val progress: String? = null)
