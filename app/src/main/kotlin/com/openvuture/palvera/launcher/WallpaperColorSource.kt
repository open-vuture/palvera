package com.openvuture.palvera.launcher

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Any tone may be null: the platform reports zero to three, none for some live wallpapers. */
data class WallpaperTones(
    val primary: Int? = null,
    val secondary: Int? = null,
    val tertiary: Int? = null,
    /** getMainColors is hidden, so three tones are all there is for a foreign wallpaper. */
    val all: List<Int> = listOfNotNull(primary, secondary, tertiary),
    /** Measured on the picture itself when the wallpaper is Palvera's own; see [MeasuredWallpaper]. */
    val measuredMain: MainColour? = null,
    /** The picture's strongest colour families, measured like [measuredMain]; empty when not measured. */
    val swatches: List<Int> = emptyList(),
)

/** A hue in degrees and the saturation the picture typically shows it at. */
data class MainColour(val hue: Float, val saturation: Float)

/** Main colour measured by Palvera's live wallpaper, handed over before colours change. */
object MeasuredWallpaper {
    @Volatile
    var main: MainColour? = null

    @Volatile
    var swatches: List<Int> = emptyList()
}

/** Raw wallpaper ARGB for the theme; getWallpaperColors (API 27), no bitmap read. */
class WallpaperColorSource(private val context: Context) {

    fun currentTones(): WallpaperTones {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return WallpaperTones()

        return try {
            val colors = WallpaperManager.getInstance(context)
                .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?: return WallpaperTones()

            val ownWallpaper = WallpaperManager.getInstance(context).wallpaperInfo?.packageName == context.packageName
            WallpaperTones(
                primary = colors.primaryColor.toArgb(),
                secondary = colors.secondaryColor?.toArgb(),
                tertiary = colors.tertiaryColor?.toArgb(),
                measuredMain = if (ownWallpaper) MeasuredWallpaper.main else null,
                swatches = if (ownWallpaper) MeasuredWallpaper.swatches else emptyList(),
            )
        } catch (e: Exception) {
            // Some vendor skins throw here for live wallpapers rather than returning null.
            Log.w(TAG, "cannot read wallpaper colours, falling back to the palette", e)
            WallpaperTones()
        }
    }

    fun observeTones(): Flow<WallpaperTones> = callbackFlow {
        trySend(currentTones())

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            awaitClose { }
            return@callbackFlow
        }

        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { _, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) trySend(currentTones())
        }

        try {
            manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            Log.w(TAG, "cannot subscribe to wallpaper colour changes", e)
            awaitClose { }
            return@callbackFlow
        }

        awaitClose { manager.removeOnColorsChangedListener(listener) }
    }

    private companion object {
        const val TAG = "WallpaperColors"
    }
}
