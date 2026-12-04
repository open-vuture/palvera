package com.openvuture.palvera.launcher.widgets

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.openvuture.palvera.HomeActivity
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.canPostNotifications

/** System alarm so the end rings with the launcher killed; inexact without exact-alarm grant. */
class TimerAlarm(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun schedule(endsAt: Long) {
        val pending = pendingIntent()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending)
        } else {
            Log.i(TAG, "exact alarms not allowed, the timer may ring late")
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endsAt, pending)
        }
    }

    fun cancel() {
        alarms.cancel(pendingIntent())
        context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, TimerFinishedReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    internal companion object {
        const val TAG = "TimerAlarm"
        const val REQUEST_CODE = 41
        const val NOTIFICATION_ID = 41
        const val CHANNEL_ID = "timer"
    }
}

/** Rings: one notification on the alarm channel, which opens the home screen when tapped. */
class TimerFinishedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!canPostNotifications(context)) {
            Log.w(TimerAlarm.TAG, "timer finished, but notifications are not allowed")
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel(context))
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, TimerAlarm.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(context.getString(R.string.widget_timer_notification_title))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(TimerAlarm.NOTIFICATION_ID, notification)
    }

    private fun channel(context: Context) = NotificationChannel(
        TimerAlarm.CHANNEL_ID,
        context.getString(R.string.widget_timer),
        NotificationManager.IMPORTANCE_HIGH,
    ).apply {
        description = context.getString(R.string.widget_timer_channel_description)
        setSound(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
        )
    }
}
