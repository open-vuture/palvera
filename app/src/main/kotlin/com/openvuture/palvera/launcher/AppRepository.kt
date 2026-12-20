package com.openvuture.palvera.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/** LauncherApps, not PackageManager: only it lists work-profile apps. */
class AppRepository(context: Context) {

    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager =
        context.getSystemService(Context.USER_SERVICE) as UserManager

    @Volatile
    private var activities: Map<String, LauncherActivityInfo> = emptyMap()

    /** getBadgedIcon returns a new instance each call; caching avoids re-rasterising per keystroke. */
    private val iconCache = ConcurrentHashMap<String, Drawable>()

    /** registerCallback needs a looper thread; a background one keeps loadApps off the frame path. */
    private val callbackThread = HandlerThread("palvera-app-list").apply { start() }
    private val callbackHandler = Handler(callbackThread.looper)

    /** A locked work profile throws on getActivityList; reuse its last list so icons don't vanish. */
    private val lastListedByProfile = ConcurrentHashMap<Long, List<LauncherActivityInfo>>()

    /** Re-reads everything rather than patching; incremental updates drift out of sync. */
    fun observeApps(): Flow<List<InstalledApp>> = callbackFlow {
        trySend(loadApps())

        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = reload()
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = reload()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = reload()

            override fun onPackagesAvailable(
                packageNames: Array<out String>?,
                user: UserHandle?,
                replacing: Boolean,
            ) = reload()

            override fun onPackagesUnavailable(
                packageNames: Array<out String>?,
                user: UserHandle?,
                replacing: Boolean,
            ) = reload()

            private fun reload() {
                trySend(loadApps())
            }
        }

        launcherApps.registerCallback(callback, callbackHandler)
        awaitClose { launcherApps.unregisterCallback(callback) }
    }.conflate()

    /** Sorted case-insensitively by label; package order looks arbitrary. */
    fun loadApps(): List<InstalledApp> {
        val found = LinkedHashMap<String, LauncherActivityInfo>()
        val apps = mutableListOf<InstalledApp>()
        val currentSerials = mutableSetOf<Long>()

        for (user in profiles()) {
            val serial = serialFor(user)
            currentSerials += serial

            val fresh = try {
                launcherApps.getActivityList(null, user)
            } catch (e: SecurityException) {
                Log.w(TAG, "cannot list apps for profile serial $serial, using its last known list", e)
                null
            }
            // A locked or quiet profile may throw or answer empty; both mean unavailable, not uninstalled.
            val listed = if (fresh.isNullOrEmpty()) {
                lastListedByProfile[serial] ?: continue
            } else {
                fresh.also { lastListedByProfile[serial] = it }
            }

            for (activity in listed) {
                val app = InstalledApp(
                    packageName = activity.componentName.packageName,
                    activityName = activity.componentName.className,
                    profileSerial = serial,
                    label = activity.label.toString(),
                    installedAt = activity.firstInstallTime,
                )
                found[app.componentKey] = activity
                apps += app
            }
        }

        activities = found
        // A profile the user removed takes its remembered list with it.
        lastListedByProfile.keys.retainAll(currentSerials)
        // Cleared, not pruned: an updated package keeps its key and would keep its old icon.
        iconCache.clear()
        return apps.sortedBy { it.searchLabel }
    }

    /** Same instance per app, so callers can cache the rasterised bitmap; null if the app vanished. */
    fun iconFor(app: InstalledApp): Drawable? {
        iconCache[app.componentKey]?.let { return it }

        val activity = activities[app.componentKey] ?: return null
        return try {
            activity.getBadgedIcon(0).also { iconCache[app.componentKey] = it }
        } catch (e: Exception) {
            Log.w(TAG, "cannot load icon for ${app.componentKey}", e)
            null
        }
    }

    /** Null sourceBounds animates from screen centre; returns false when the launch failed. */
    fun launch(app: InstalledApp, sourceBounds: Rect?): Boolean {
        val user = userFor(app) ?: return false
        val component = ComponentName(app.packageName, app.activityName)
        return try {
            launcherApps.startMainActivity(component, user, sourceBounds, null)
            true
        } catch (e: Exception) {
            // Usually uninstalled since the list was built; the callback refreshes, the caller tells the user.
            Log.w(TAG, "cannot launch ${app.componentKey}", e)
            false
        }
    }

    fun openAppInfo(app: InstalledApp, sourceBounds: Rect?): Boolean {
        val user = userFor(app) ?: return false
        return try {
            launcherApps.startAppDetailsActivity(
                ComponentName(app.packageName, app.activityName),
                user,
                sourceBounds,
                null,
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "cannot open app info for ${app.componentKey}", e)
            false
        }
    }

    private fun userFor(app: InstalledApp): UserHandle? {
        val user = activities[app.componentKey]?.user
        if (user == null) Log.w(TAG, "no live activity for ${app.componentKey}")
        return user
    }

    private fun profiles(): List<UserHandle> = try {
        userManager.userProfiles.ifEmpty { listOf(Process.myUserHandle()) }
    } catch (e: SecurityException) {
        Log.w(TAG, "cannot enumerate user profiles, falling back to the current one", e)
        listOf(Process.myUserHandle())
    }

    private fun serialFor(user: UserHandle): Long = try {
        userManager.getSerialNumberForUser(user)
    } catch (e: SecurityException) {
        Log.w(TAG, "cannot read serial for a profile, using a fallback id instead", e)
        // Negative so it never collides with a real serial (the hash is the small user id).
        -user.hashCode().toLong() - 1
    }

    private companion object {
        const val TAG = "AppRepository"
    }
}
