package com.openvuture.palvera.launcher

import android.content.Context
import android.content.Intent

/** The AppEntry alias: opens Palvera from other launchers, or its settings when it already is home. */
object AppListEntry {
    /** Must match the `activity-alias` name in AndroidManifest.xml. */
    private const val ALIAS_CLASS = "com.openvuture.palvera.AppEntry"

    fun cameFromAppList(intent: Intent?): Boolean = intent?.component?.className == ALIAS_CLASS

    fun isPalveraTheHome(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return home.resolveActivity(context.packageManager)?.packageName == context.packageName
    }
}
