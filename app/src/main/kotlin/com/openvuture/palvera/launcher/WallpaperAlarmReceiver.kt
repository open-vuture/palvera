package com.openvuture.palvera.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.openvuture.palvera.data.PalveraStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Runs the wallpaper timer while the launcher is not running, and reschedules after a reboot. */
class WallpaperAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val application = context.applicationContext
        val action = intent.action

        // The process may die when onReceive returns; `goAsync` keeps it alive for the slow work.
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(WORK_TIMEOUT_MS) { handle(application, action) }
                    ?: Log.w(TAG, "gave up on $action after ${WORK_TIMEOUT_MS}ms")
            } catch (e: Exception) {
                // Nothing above catches; an exception here would crash a process the user never opened.
                Log.w(TAG, "could not handle $action", e)
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun handle(context: Context, action: String?) {
        val rotation = WallpaperRotation(context)

        when (action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                // Reboots and updates drop alarms silently; without this the slideshow just stops.
                val settings = PalveraStore(context).settings.first().wallpaper
                rotation.reschedule(settings)
            }

            WallpaperRotation.ACTION_ADVANCE -> rotation.advance(System.currentTimeMillis())

            else -> Log.w(TAG, "ignoring an intent this receiver did not ask for: $action")
        }
    }

    private companion object {
        const val TAG = "WallpaperAlarm"

        /** Under the ~10 s receiver limit; after a timeout the next alarm tries again. */
        const val WORK_TIMEOUT_MS = 9_000L
    }
}
