package com.openvuture.palvera.launcher.live

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/** While the live wallpaper is active, setBitmap must not touch home or it replaces it. */
object LiveWallpaper {

    fun component(context: Context) = ComponentName(context, PalveraWallpaperService::class.java)

    fun isActive(context: Context): Boolean = try {
        WallpaperManager.getInstance(context).wallpaperInfo?.component == component(context)
    } catch (e: SecurityException) {
        Log.w(TAG, "the platform will not say which live wallpaper is up", e)
        false
    }

    /** The lock screen has its own wallpaper info from Android 14; before that it follows the home screen. */
    fun isOnLock(context: Context): Boolean = try {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            WallpaperManager.getInstance(context).getWallpaperInfo(WallpaperManager.FLAG_LOCK)?.component == component(context)
    } catch (e: SecurityException) {
        Log.w(TAG, "the platform will not say which live wallpaper is on the lock screen", e)
        false
    }

    /** The system's preview of this live wallpaper, with its own "Set wallpaper" button. Only the user can confirm it. */
    fun chooserIntent(context: Context): Intent =
        Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
            .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component(context))

    private const val TAG = "LiveWallpaper"
}
