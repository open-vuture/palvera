package com.openvuture.palvera.launcher.depth

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.openvuture.palvera.HomeActivity
import com.openvuture.palvera.R
import com.openvuture.palvera.launcher.canPostNotifications

/** The quiet, ongoing notification while pictures are prepared for the depth effect and the outline. */
class PreparingNotice(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var channelMade = false

    /** [done] of [total] pictures are through; nothing shows without the permission. */
    fun show(done: Int, total: Int) {
        if (!canPostNotifications(context)) return
        if (!channelMade) {
            manager.createNotificationChannel(channel())
            channelMade = true
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.palvera_flower)
            .setContentTitle(context.getString(R.string.preparing_title))
            .setContentText(context.getString(R.string.preparing_progress, done, total))
            .setProgress(total, done, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(open)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun clear() = manager.cancel(NOTIFICATION_ID)

    private fun channel() = NotificationChannel(
        CHANNEL_ID,
        context.getString(R.string.preparing_channel),
        NotificationManager.IMPORTANCE_LOW,
    ).apply {
        description = context.getString(R.string.preparing_channel_description)
    }

    companion object {
        private const val CHANNEL_ID = "preparing"

        /** Apart from the timer's 41. */
        private const val NOTIFICATION_ID = 42
    }
}
