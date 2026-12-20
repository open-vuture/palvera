package com.openvuture.palvera.launcher.island

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.util.Log
import android.util.LruCache
import com.openvuture.palvera.launcher.PalveraNotificationListener
import com.openvuture.palvera.launcher.PostedNotification
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

/** One page per app, its newest notification; icon and label resolve here, off the frame path. */
class NotificationIslandSource(private val context: Context) {

    private val packages: PackageManager = context.packageManager
    private val labels = LruCache<String, String>(CACHE_ENTRIES)

    // Once per controller: a collector restarted by another source's switch must not drop every page.
    private val startedAt = System.currentTimeMillis()

    /** Posted since start, or old rows would all come back; a running timer counts whenever it began. */
    fun observe(): Flow<List<IslandEvent>> = flow {
        emitAll(
            PalveraNotificationListener.posted
                .map { posted ->
                    posted.filter { it.postedAt >= startedAt || it.isTimer }
                        .groupBy { it.packageName to it.profileSerial }
                        .values
                        .map { fromOneApp -> fromOneApp.maxBy { it.postedAt } }
                        .sortedBy { it.postedAt }
                }
                .distinctUntilChangedBy { newest -> newest.map { it.key to it.postedAt } }
                .map { newest -> newest.map(::toEvent) },
        )
    }
        .onStart { PalveraNotificationListener.setWanted(true) }
        .onCompletion { PalveraNotificationListener.setWanted(false) }
        .flowOn(Dispatchers.Default)

    private fun toEvent(posted: PostedNotification): IslandEvent = IslandEvent(
        source = IslandSourceKind.Notification,
        // Per app, so a new message replaces that app's page instead of adding one.
        key = "notification:${posted.packageName}:${posted.profileSerial}",
        presence = IslandPresence.Standing,
        content = IslandContent.Notification(
            postedKey = posted.key,
            postedAt = posted.postedAt,
            packageName = posted.packageName,
            appLabel = labelFor(posted.packageName),
            title = posted.title,
            text = posted.text,
            icon = iconFor(posted.smallIcon),
            open = posted.open,
        ),
    )

    private fun labelFor(packageName: String): String = labels[packageName] ?: run {
        val label = try {
            packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            // Uninstalled meanwhile; the package name is the honest fallback.
            Log.w(TAG, "no label for $packageName", e)
            packageName
        }
        labels.put(packageName, label)
        label
    }

    /** Not cached per package: apps draw changing icons, and below Android 12 there is no stable key. */
    private fun iconFor(icon: Icon?): Bitmap? =
        icon?.loadDrawable(context)?.toBitmap(ICON_PX)

    private companion object {
        const val TAG = "IslandNotifications"

        /** Enough for the apps that notify in one sitting; small enough not to hold artwork. */
        const val CACHE_ENTRIES = 24

        /** Drawn at 16dp on a 3x screen, with headroom. A notification icon is a mono glyph. */
        const val ICON_PX = 64
    }
}

/** Null instead of a blank bitmap: an empty square reads as a broken icon. */
private fun Drawable.toBitmap(sizePx: Int): Bitmap? {
    if (sizePx <= 0) return null
    if (intrinsicWidth == 0 || intrinsicHeight == 0) return null

    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, sizePx, sizePx)
    draw(canvas)
    return bitmap
}
