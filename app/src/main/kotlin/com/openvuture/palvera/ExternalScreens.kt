package com.openvuture.palvera

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import com.openvuture.palvera.launcher.AppListEntry
import com.openvuture.palvera.ui.Overlay
import com.openvuture.palvera.ui.PalveraViewModel
import com.openvuture.palvera.ui.settings.SettingsSection

/** The public repository, linked from About. */
internal const val SOURCE_CODE_URL = "https://github.com/open-vuture/palvera"

/** Palvera's public Matrix room. */
internal const val CHAT_URL = "https://matrix.to/#/#palvera:matrix.openvuture.com"

class ExternalScreens(
    private val activity: ComponentActivity,
    private val viewModel: () -> PalveraViewModel,
) {
    /** The system's preview of Palvera's live wallpaper; onStart reads whether it was set. */
    fun openLiveWallpaper() {
        try {
            activity.startActivity(viewModel().wallpaper.liveWallpaperIntent())
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "no live wallpaper picker", e)
            viewModel().report(R.string.wallpaper_no_live_picker)
        }
    }

    fun openWebPage(url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "no browser for $url", e)
            viewModel().report(R.string.common_no_browser, url)
        }
    }

    fun openSystemSettings() {
        try {
            activity.startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "no settings app", e)
            viewModel().report(R.string.settings_system_settings_not_opened)
        }
    }

    /** Opens settings only while Palvera is the home screen; otherwise the tap just shows Palvera. */
    fun openSettingsFromAppList(intent: Intent?): Boolean {
        if (!AppListEntry.cameFromAppList(intent) || !AppListEntry.isPalveraTheHome(activity)) return false
        viewModel().showOverlay(Overlay.Settings())
        return true
    }

    /** True when handled, so the shared singleTask intent does not also fire home and close settings. */
    fun openIslandSettingsIfAsked(intent: Intent?): Boolean {
        if (intent?.getBooleanExtra(HomeActivity.EXTRA_OPEN_ISLAND_SETTINGS, false) != true) return false

        // Removed so a later relaunch from recents does not open settings again.
        intent.removeExtra(HomeActivity.EXTRA_OPEN_ISLAND_SETTINGS)
        viewModel().showOverlay(Overlay.Settings(SettingsSection.Island))
        return true
    }

    /** No runtime dialog exists for notification access; the user must switch it on in this list. */
    fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        if (intent.resolveActivity(activity.packageManager) != null) {
            activity.startActivity(intent)
        } else {
            // Some vendor images move or drop the screen entirely.
            viewModel().reportMissingNotificationSettings()
        }
    }

    /** No app dialog can enable the island's service; the result arrives in onStart. */
    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        if (intent.resolveActivity(activity.packageManager) != null) {
            activity.startActivity(intent)
        } else {
            viewModel().reportMissingAccessibilitySettings()
        }
    }

    private companion object {
        /** The activity's tag, as before this was split out of it. */
        const val TAG = "HomeActivity"
    }
}
