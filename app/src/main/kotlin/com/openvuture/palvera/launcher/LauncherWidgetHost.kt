package com.openvuture.palvera.launcher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.core.graphics.drawable.toBitmap

/** No Drawable: it breaks data class equality and recomposes on every emission. */
data class WidgetChoice(
    val label: String,
    val packageName: String,
    val providerClass: String,
    val minHeightCells: Int,
    val needsConfiguration: Boolean,
) {
    val key: String = "$packageName/$providerClass"
}

/** Every widget one app offers, so the picker groups by app. */
data class WidgetGroup(
    val packageName: String,
    val appLabel: String,
    val choices: List<WidgetChoice>,
)

/** Widgets are identified by allocated id, not provider name: two copies are two ids. */
class LauncherWidgetHost(context: Context) {

    private val appContext = context.applicationContext
    private val host: AppWidgetHost = SafeWidgetHost(appContext, HOST_ID)
    private val manager = AppWidgetManager.getInstance(appContext)
    // Previews are decoded from several threads at once, one per visible row in the picker.
    private val previewLock = Any()
    private val previews = mutableMapOf<String, Bitmap?>()

    /** `installedProviders` is a binder call; the picker would otherwise make one per row. */
    @Volatile
    private var providerCache: List<AppWidgetProviderInfo>? = null

    private var listening = false

    /** Pair with [stopListening]: a listening host keeps every provider updating behind the screen. */
    fun startListening() {
        if (listening) return
        try {
            host.startListening()
            listening = true
        } catch (e: RuntimeException) {
            // Some ROMs throw here mid-update; a home screen without live widgets beats one that won't start.
            Log.w(TAG, "cannot start the widget host", e)
        }
    }

    fun stopListening() {
        if (!listening) return
        listening = false
        try {
            host.stopListening()
        } catch (e: RuntimeException) {
            Log.w(TAG, "cannot stop the widget host", e)
        }
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    /** Gives an id back, so an abandoned bind does not leak an entry in the host. */
    fun release(appWidgetId: Int) = host.deleteAppWidgetId(appWidgetId)

    /** Every id this host still owns, which is what a stored panel is reconciled against. */
    fun liveIds(): Set<Int> = host.appWidgetIds.toSet()

    fun infoFor(appWidgetId: Int): AppWidgetProviderInfo? =
        manager.getAppWidgetInfo(appWidgetId)

    /** Binds silently, as the default home may; false means consent is needed: [consentIntent]. */
    fun bind(appWidgetId: Int, choice: WidgetChoice): Boolean {
        val provider = providerFor(choice) ?: return false
        return try {
            manager.bindAppWidgetIdIfAllowed(appWidgetId, provider.profile, provider.provider, null)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "cannot bind widget ${choice.key}", e)
            false
        }
    }

    /** The system's own "allow this widget" dialog, for when [bind] was refused. */
    fun consentIntent(appWidgetId: Int, choice: WidgetChoice): Intent? {
        val provider = providerFor(choice) ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile)
        }
    }

    /** Through the host: configure activities are usually not exported, only the system may start them. */
    fun startConfigure(activity: Activity, appWidgetId: Int, requestCode: Int): Boolean = try {
        host.startAppWidgetConfigureActivityForResult(activity, appWidgetId, 0, requestCode, null)
        true
    } catch (e: Exception) {
        Log.w(TAG, "cannot open the setup screen for widget $appWidgetId", e)
        false
    }

    /** Horizontal and vertical padding the host view puts around the provider's own layout, in px. */
    fun innerPaddingPx(info: AppWidgetProviderInfo): Pair<Int, Int> {
        val padding = AppWidgetHostView.getDefaultPaddingForWidget(appContext, info.provider, null)
        return (padding.left + padding.right) to (padding.top + padding.bottom)
    }

    /** Inflated against an activity context so click handlers and theme resolve; null when unbound. */
    fun createView(activityContext: Context, appWidgetId: Int): AppWidgetHostView? {
        val info = infoFor(appWidgetId) ?: return null
        return try {
            host.createView(activityContext, appWidgetId, info)
        } catch (e: RuntimeException) {
            Log.w(TAG, "cannot inflate widget $appWidgetId", e)
            null
        }
    }

    fun resize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        // A resize can re-apply the provider's views behind the notice.
        if ((view as? SafeWidgetView)?.broken == true) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.updateAppWidgetSize(Bundle.EMPTY, listOf(android.util.SizeF(widthDp.toFloat(), heightDp.toFloat())))
            } else {
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(Bundle.EMPTY, widthDp, heightDp, widthDp, heightDp)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "cannot resize widget ${view.appWidgetId} to ${widthDp}x$heightDp dp", e)
        }
    }

    fun availableByApp(): List<WidgetGroup> = providers()
        .mapNotNull { it.toChoice() }
        .groupBy { it.packageName }
        .map { (packageName, choices) ->
            WidgetGroup(
                packageName = packageName,
                appLabel = appLabelOf(packageName),
                choices = choices.sortedBy { it.label.lowercase() },
            )
        }
        .sortedBy { it.appLabel.lowercase() }

    /** Rasterised once, like a preview. */
    fun appIconOf(packageName: String, sizePx: Int): Bitmap? =
        cachedBitmap("app:$packageName") {
            try {
                appContext.packageManager.getApplicationIcon(packageName)
            } catch (e: PackageManager.NameNotFoundException) {
                Log.w(TAG, "no icon for $packageName", e)
                null
            }?.toBitmap(width = sizePx, height = sizePx)
        }

    private fun appLabelOf(packageName: String): String = try {
        val manager = appContext.packageManager
        manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        Log.w(TAG, "no label for $packageName", e)
        packageName
    }

    private fun providers(): List<AppWidgetProviderInfo> =
        providerCache ?: manager.installedProviders.also { providerCache = it }

    fun previewOf(choice: WidgetChoice, sizePx: Int): Bitmap? = cachedBitmap(choice.key) {
        val provider = providerFor(choice)
        val density = appContext.resources.displayMetrics.densityDpi
        val artwork = try {
            provider?.loadPreviewImage(appContext, density)
                ?: provider?.loadIcon(appContext, density)
        } catch (e: Exception) {
            // Some providers ship a preview their own resources cannot resolve.
            Log.w(TAG, "cannot load a preview for ${choice.key}", e)
            null
        }
        artwork?.toBitmap(width = sizePx, height = sizePx)
    }

    /** Remembers a null too: an app with no preview must not be asked again per frame. */
    private fun cachedBitmap(key: String, draw: () -> Bitmap?): Bitmap? {
        synchronized(previewLock) {
            if (previews.containsKey(key)) return previews[key]
        }
        val rendered = draw()
        synchronized(previewLock) { previews[key] = rendered }
        return rendered
    }

    private fun providerFor(choice: WidgetChoice): AppWidgetProviderInfo? =
        providers().firstOrNull {
            it.provider == ComponentName(choice.packageName, choice.providerClass)
        }

    private fun AppWidgetProviderInfo.toChoice(): WidgetChoice? {
        val label = loadLabel(appContext.packageManager)?.trim().orEmpty()
        if (label.isEmpty()) return null

        val cellHeight = (minHeight / appContext.resources.displayMetrics.density / CELL_DP)
        return WidgetChoice(
            label = label,
            packageName = provider.packageName,
            providerClass = provider.className,
            minHeightCells = kotlin.math.ceil(cellHeight).toInt().coerceAtLeast(1),
            needsConfiguration = configure != null,
        )
    }

    private companion object {
        const val TAG = "LauncherWidgetHost"

        /** Any constant, as long as it never changes: the platform keys bound ids by it. */
        const val HOST_ID = 0x50414C56

        /** The style guide's cell, so a widget's minimum height maps onto the icon raster. */
        const val CELL_DP = 72f
    }
}
