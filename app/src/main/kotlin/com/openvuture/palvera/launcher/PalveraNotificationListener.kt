package com.openvuture.palvera.launcher

import android.app.PendingIntent
import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Must be bound for getActiveSessions; reads the stream only while [wanted] is on. */
class PalveraNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        connected = true
        publish()
    }

    override fun onListenerDisconnected() {
        connected = false
        _posted.value = emptyList()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = publish()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = publish()

    /** Under the lock of [setWanted], or a late publish refills the list after switch-off. */
    private fun publish() = synchronized(lock) {
        if (readers == 0 || !connected) {
            if (_posted.value.isNotEmpty()) _posted.value = emptyList()
            return
        }

        _posted.value = try {
            activeNotifications.orEmpty().mapNotNull { it.toPosted(packageName) }
        } catch (e: SecurityException) {
            // The grant was revoked between the callback and the read.
            Log.w(TAG, "no longer allowed to read notifications", e)
            emptyList()
        }
    }

    companion object {
        private const val TAG = "PalveraNotifications"

        private val _posted = MutableStateFlow<List<PostedNotification>>(emptyList())

        /** Newest last. */
        val posted: StateFlow<List<PostedNotification>> = _posted.asStateFlow()

        private val lock = Any()

        @Volatile
        private var connected = false

        /** A count, not a flag: the second collector finishing must not stop the first. */
        private var readers = 0

        /** Off clears the list, so nothing lingers in memory. */
        fun setWanted(value: Boolean) = synchronized(lock) {
            readers = if (value) readers + 1 else (readers - 1).coerceAtLeast(0)
            if (readers == 0) _posted.value = emptyList()
        }
    }
}

/** A copy of five fields, not a live StatusBarNotification handle. */
data class PostedNotification(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postedAt: Long,
    val smallIcon: android.graphics.drawable.Icon?,
    val open: PendingIntent?,
)

/** Filters ongoing rows, group summaries and the media notification so the queue empties. */
private fun StatusBarNotification.toPosted(ownPackage: String): PostedNotification? {
    val extras = notification?.extras ?: return null
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

    if (!isWorthShowing(
            packageName = packageName,
            ownPackage = ownPackage,
            isOngoing = isOngoing,
            isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            hasMediaSession = extras.containsKey(Notification.EXTRA_MEDIA_SESSION),
            title = title,
            text = text,
        )
    ) {
        return null
    }

    return PostedNotification(
        key = key,
        packageName = packageName,
        title = title,
        text = text,
        postedAt = postTime,
        smallIcon = notification.smallIcon,
        open = notification.contentIntent,
    )
}

/** Internal so the filter can be unit-tested without a device. */
internal fun isWorthShowing(
    packageName: String,
    ownPackage: String,
    isOngoing: Boolean,
    isGroupSummary: Boolean,
    hasMediaSession: Boolean,
    title: String,
    text: String,
): Boolean = when {
    // The launcher's own foreground-service row, which is on screen *because* of the island.
    packageName == ownPackage -> false

    // A permanent row is a status, not news. It would sit at the head of the queue for ever.
    isOngoing -> false

    // The header above rows that are themselves in the list; showing both shows everything twice.
    isGroupSummary -> false

    // The player's own notification. The media source already has this, with transport controls.
    hasMediaSession -> false

    // Nothing to read. Some apps post an icon-only row to keep a channel alive.
    title.isBlank() && text.isBlank() -> false

    else -> true
}
