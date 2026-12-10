package com.openvuture.palvera.launcher

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.util.Log
import com.openvuture.palvera.data.PixelRect
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import com.openvuture.palvera.data.WallpaperTarget
import com.openvuture.palvera.data.cropWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import android.view.Display
import android.view.Surface
import android.view.WindowManager

/** Draws the fitted bitmap itself: a visibleCropHint cannot express letterbox or zoom. */
class WallpaperSetter(private val context: Context) {

    private val manager: WallpaperManager get() = WallpaperManager.getInstance(context)

    /** The display size, not getDesiredMinimumWidth, or the picture is fitted twice. */
    fun canvasSize(): Pair<Int, Int> {
        val display = (context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY)
            ?: return context.resources.displayMetrics.let { it.widthPixels.coerceAtLeast(1) to it.heightPixels.coerceAtLeast(1) }
        val size = Point()
        // Up to Android 14 displayMetrics leaves out the navigation bar; the wallpaper covers it (issue #6).
        @Suppress("DEPRECATION")
        display.getRealSize(size)
        return size.x.coerceAtLeast(1) to size.y.coerceAtLeast(1)
    }

    /** A landscape picture is fitted to the screen on its side, however the phone is held. */
    fun canvasFor(orientation: WallpaperOrientation): Pair<Int, Int> {
        val (width, height) = canvasSize()
        val long = maxOf(width, height)
        val short = minOf(width, height)
        return if (orientation == WallpaperOrientation.Landscape) long to short else short to long
    }

    /** Orientation at rotation 0; its lock screen shows that orientation's picture. */
    fun naturalOrientation(): WallpaperOrientation {
        val (width, height) = canvasSize()
        val now = WallpaperOrientation.of(width, height)
        @Suppress("DEPRECATION") // Context.display needs API 30; minSdk is 26.
        val rotation = (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
        val turned = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
        return if (!turned) now else if (now == WallpaperOrientation.Portrait) WallpaperOrientation.Landscape else WallpaperOrientation.Portrait
    }

    /** Returns false instead of throwing: it also runs from a background alarm. */
    suspend fun apply(
        source: Bitmap,
        entry: WallpaperEntry,
        target: WallpaperTarget,
        /** The canvas to fit to: the screen as it stands, or the lock screen's own orientation. */
        canvas: Pair<Int, Int> = canvasSize(),
    ): Boolean = withContext(Dispatchers.IO) {
        val (width, height) = canvas

        val fitted = try {
            render(source, entry, width, height)
        } catch (e: OutOfMemoryError) {
            // Screen-sized ARGB bitmaps are tens of MB on tablets; failing here is survivable.
            Log.w(TAG, "not enough memory to draw the wallpaper", e)
            return@withContext false
        }

        try {
            writeTo(fitted, target)
            true
        } catch (e: IOException) {
            Log.w(TAG, "the platform refused the wallpaper", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "the platform rejected the wallpaper bitmap", e)
            false
        } finally {
            fitted.recycle()
        }
    }

    /** Exactly the bitmap [apply] puts on the wall, so the depth effect can find its subject. */
    internal fun render(
        source: Bitmap,
        entry: WallpaperEntry,
        width: Int,
        height: Int,
    ): Bitmap {
        val window = cropWindow(source.width, source.height, width, height, entry)
        val canvasBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)

        // The letterbox band takes the picture's average colour; black bars read as a mistake.
        if (window.hasLetterbox(PixelRect.ofSize(width, height))) {
            canvas.drawColor(averageColourOf(source))
        }

        canvas.drawBitmap(source, window.source.toRect(), window.destination.toRect(), FILTER)
        return canvasBitmap
    }

    /** Read right after a write so the depth effect can tell if the picture changed. */
    fun homeWallpaperId(): Int? = try {
        manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM).takeIf { it >= 0 }
    } catch (e: SecurityException) {
        Log.w(TAG, "the platform will not say which wallpaper is up", e)
        null
    }

    /** The lock screen is its own wallpaper from Android 7, which is below this app's floor. */
    private fun writeTo(bitmap: Bitmap, target: WallpaperTarget) {
        val flags = when (target) {
            WallpaperTarget.Home -> WallpaperManager.FLAG_SYSTEM
            WallpaperTarget.Lock -> WallpaperManager.FLAG_LOCK
            WallpaperTarget.Both -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        manager.setBitmap(bitmap, null, true, flags)
    }

    private fun PixelRect.toRect() = Rect(left, top, right, bottom)

    private companion object {
        const val TAG = "WallpaperSetter"

        /** Bilinear, because the picture is being scaled to the screen and nearest looks it. */
        val FILTER = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    }
}

/** Mean colour by scaling to 1x1 (a box filter); black when scaling fails. */
internal fun averageColourOf(source: Bitmap): Int = try {
    Bitmap.createScaledBitmap(source, 1, 1, true).let { pixel ->
        pixel.getPixel(0, 0).also {
            // A 1px source comes back uncopied and is the caller's to recycle.
            if (pixel !== source) pixel.recycle()
        }
    }
} catch (e: IllegalArgumentException) {
    Log.w("WallpaperSetter", "cannot read the picture's average colour", e)
    0xFF000000.toInt()
}
