package com.openvuture.palvera.launcher.island

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Next alarm via `getNextAlarmClock()` (time and intent only); timers have no API at all. */
class AlarmIslandSource(private val context: Context) {

    private val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun observe(): Flow<IslandEvent?> = callbackFlow {
        var previousTrigger = 0L

        fun publish() {
            val next = nextAlarmTrigger()
            val changed = next != previousTrigger && previousTrigger != 0L
            previousTrigger = next
            trySend(alarmEvent(System.currentTimeMillis(), next, changed))
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = publish()
        }

        context.registerReceiver(
            receiver,
            IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED),
        )

        // The alarm already set at start is not announced as a change.
        previousTrigger = nextAlarmTrigger()
        trySend(alarmEvent(System.currentTimeMillis(), previousTrigger, changed = false))

        // Nothing broadcasts when an alarm enters its last hour, so wake for it or it never stands.
        val entersWindow = launch {
            while (isActive) {
                val trigger = nextAlarmTrigger()
                val untilWindow = trigger - STANDING_WINDOW_MS - System.currentTimeMillis()
                delay(untilWindow.coerceAtLeast(WAKE_INTERVAL_MS))
                trySend(alarmEvent(System.currentTimeMillis(), nextAlarmTrigger(), changed = false))
            }
        }

        awaitClose {
            entersWindow.cancel()
            context.unregisterReceiver(receiver)
        }
    }.distinctUntilChanged()

    /** Zero when nothing is set, or when another app owns the alarm and will not say. */
    private fun nextAlarmTrigger(): Long = alarms.nextAlarmClock?.triggerTime ?: 0L
}

/** Standing inside [STANDING_WINDOW_MS] of ringing; setting one is a notice at any distance. */
fun alarmEvent(now: Long, triggerAtMillis: Long, changed: Boolean): IslandEvent? {
    if (triggerAtMillis <= now) return null

    val soon = triggerAtMillis - now <= STANDING_WINDOW_MS

    val presence = when {
        // Next-hour alarm announces and stays; tomorrow's confirms once, then waits for its last hour.
        changed && soon -> IslandPresence.Arriving
        changed -> IslandPresence.Passing
        soon -> IslandPresence.Standing
        else -> return null
    }

    return IslandEvent(
        source = IslandSourceKind.Alarm,
        // Keyed on the time, so moving an alarm replaces the entry rather than queueing behind it.
        key = "alarm@$triggerAtMillis",
        presence = presence,
        content = IslandContent.Alarm(triggerAtMillis = triggerAtMillis),
    )
}

/** An hour. Near enough that the alarm is the next thing that will happen. */
const val STANDING_WINDOW_MS = 60 * 60 * 1_000L

/** Longest sleep when no exact wake time applies (none set, or past), so the loop cannot spin. */
private const val WAKE_INTERVAL_MS = 15 * 60 * 1_000L

