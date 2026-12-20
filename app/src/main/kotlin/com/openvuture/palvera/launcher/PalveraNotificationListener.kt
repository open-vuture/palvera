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
        running = this
        publish()
    }

    override fun onListenerDisconnected() {
        // A rebind connects the new instance before the old one hears it is gone.
        if (running !== this) return
        connected = false
        running = null
        _posted.value = emptyList()
        _mediaPackages.value = null
        // The system drops listeners now and then and does not always bring them back on its own.
        Log.i(TAG, "listener disconnected, asking for a rebind")
        runCatching { requestRebind(android.content.ComponentName(this, PalveraNotificationListener::class.java)) }
            .onFailure { Log.w(TAG, "rebind refused", it) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = publish()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = publish()

    /** Under the lock of [setWanted], or a late publish refills the list after switch-off. */
    private fun publish() = synchronized(lock) {
        publishMediaPackages()
        if (readers == 0 || !connected) {
            if (_posted.value.isNotEmpty()) _posted.value = emptyList()
            return
        }

        _posted.value = try {
            val users = getSystemService(android.os.UserManager::class.java)
            activeNotifications.orEmpty().mapNotNull { it.toPosted(packageName) { user -> users?.getSerialNumberForUser(user) ?: 0L } }
        } catch (e: SecurityException) {
            // The grant was revoked between the callback and the read.
            Log.w(TAG, "no longer allowed to read notifications", e)
            emptyList()
        }
    }

    /** Package names only, so it runs whether or not anyone reads the notifications themselves. */
    private fun publishMediaPackages() {
        if (!connected) return
        val packages = try {
            activeNotifications.orEmpty()
                .filter { it.notification?.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true }
                .map { it.packageName }
                .toSet()
        } catch (e: SecurityException) {
            Log.w(TAG, "no longer allowed to read notifications", e)
            emptySet()
        }
        if (packages != _mediaPackages.value) _mediaPackages.value = packages
    }

    companion object {
        private const val TAG = "PalveraNotifications"

        private val _mediaPackages = MutableStateFlow<Set<String>?>(null)

        /** Apps showing a player in the shade; null while the listener is not connected, so nobody filters on a blind list. */
        val mediaPackages: StateFlow<Set<String>?> = _mediaPackages.asStateFlow()

        private val _posted = MutableStateFlow<List<PostedNotification>>(emptyList())

        /** Newest last. */
        val posted: StateFlow<List<PostedNotification>> = _posted.asStateFlow()

        private val lock = Any()

        @Volatile
        private var connected = false

        /** A count, not a flag: the second collector finishing must not stop the first. */
        private var readers = 0

        /** The connected listener, so a reader arriving late gets what is already in the shade. */
        @Volatile
        private var running: PalveraNotificationListener? = null

        /** Off clears the list, so nothing lingers in memory. */
        fun setWanted(value: Boolean) = synchronized(lock) {
            readers = if (value) readers + 1 else (readers - 1).coerceAtLeast(0)
            if (readers == 0) _posted.value = emptyList()
            // The first reader would otherwise see nothing until the next notification arrives.
            if (value && readers == 1) running?.publish()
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
    /** `UserManager.getSerialNumberForUser`, as in a component key: tells a work app's notification apart. */
    val profileSerial: Long = 0L,
    /** A running timer, stopwatch or alarm: ongoing, yet worth a page of its own. */
    val isTimer: Boolean = false,
)

/** Filters ongoing rows, group summaries and the media notification so the queue empties. */
private fun StatusBarNotification.toPosted(ownPackage: String, serialOf: (android.os.UserHandle) -> Long): PostedNotification? {
    val extras = notification?.extras ?: return null
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
    // A counting-down chronometer is a timer; calls and recorders count up and stay out.
    val isTimer = notification.category in TIMER_CATEGORIES || extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)

    if (!isWorthShowing(
            packageName = packageName,
            ownPackage = ownPackage,
            isOngoing = isOngoing,
            isTimer = isTimer,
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
        profileSerial = serialOf(user),
        isTimer = isTimer,
    )
}

// "stopwatch" is Notification.CATEGORY_STOPWATCH, spelled out: the constant only exists from API 31.
private val TIMER_CATEGORIES = setOf(Notification.CATEGORY_ALARM, "stopwatch")

/** Internal so the filter can be unit-tested without a device. */
internal fun isWorthShowing(
    packageName: String,
    ownPackage: String,
    isOngoing: Boolean,
    isGroupSummary: Boolean,
    isTimer: Boolean = false,
    hasMediaSession: Boolean,
    title: String,
    text: String,
): Boolean = when {
    // The launcher's own foreground-service row, which is on screen *because* of the island.
    packageName == ownPackage -> false

    // A permanent row is a status, not news; a running timer is the exception worth a page.
    isOngoing && !isTimer -> false

    // The header above rows that are themselves in the list; showing both shows everything twice.
    isGroupSummary -> false

    // The player's own notification. The media source already has this, with transport controls.
    hasMediaSession -> false

    // Nothing to read. Some apps post an icon-only row to keep a channel alive.
    title.isBlank() && text.isBlank() -> false

    else -> true
}
