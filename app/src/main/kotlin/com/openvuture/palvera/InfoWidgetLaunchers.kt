package com.openvuture.palvera

import android.Manifest
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import com.openvuture.palvera.launcher.canPostNotifications
import com.openvuture.palvera.ui.InfoWidgetController
import com.openvuture.palvera.ui.widgets.InfoWidgetActions

/** What a widget tap starts; a field of HomeActivity so launchers register before start. */
class InfoWidgetLaunchers(
    private val activity: ComponentActivity,
    private val controller: () -> InfoWidgetController,
    private val report: (String) -> Unit,
) {
    private val requestCalendar = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        controller().onCalendarAccessChanged()
        // After "Don't ask again" only the app settings page can still grant it.
        if (!granted && !activity.shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)) {
            report(activity.getString(R.string.widget_allow_calendar))
            open(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}")),
                R.string.widget_no_permissions_screen,
            )
        }
    }

    /** The timer starts either way: refused notifications only mean it ends without a sound. */
    private val requestNotifications = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) report(activity.getString(R.string.widget_timer_silent_without_notifications))
        start()
    }

    fun actions(timerRunning: () -> Boolean, timerEnded: () -> Boolean) = InfoWidgetActions(
        onTimerTap = {
            when {
                timerRunning() || timerEnded() -> controller().stopTimer()
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !canPostNotifications(activity) ->
                    requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> start()
            }
        },
        onAgendaTap = {
            if (activity.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
                requestCalendar.launch(Manifest.permission.READ_CALENDAR)
            } else {
                val today = CalendarContract.CONTENT_URI.buildUpon()
                    .appendPath("time")
                    .appendPath(System.currentTimeMillis().toString())
                    .build()
                open(Intent(Intent.ACTION_VIEW, today), R.string.widget_no_calendar_app)
            }
        },
        onAlarmTap = { open(Intent(AlarmClock.ACTION_SHOW_ALARMS), R.string.widget_no_clock_app) },
        onBatteryTap = { open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), R.string.widget_no_battery_screen) },
    )

    /** Without exact alarms the timer may ring minutes late, so the grant screen is offered. */
    private fun start() {
        controller().startTimer(System.currentTimeMillis())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !activity.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        ) {
            report(activity.getString(R.string.widget_allow_exact_alarms))
            open(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${activity.packageName}")),
                R.string.widget_no_exact_alarm_screen,
            )
        }
    }

    private fun open(intent: Intent, @StringRes missing: Int) {
        try {
            activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "nothing handles $intent", e)
            report(activity.getString(missing))
        }
    }

    private companion object {
        const val TAG = "InfoWidgetLaunchers"
    }
}
