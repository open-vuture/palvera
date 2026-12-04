package com.openvuture.palvera.launcher.widgets

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.openvuture.palvera.launcher.island.BatteryReading
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

data class BatteryState(val percent: Int, val charging: Boolean)

/** Battery and next alarm from system broadcasts; neither needs a permission. */
class DeviceStatus(private val context: Context) {

    fun battery(): Flow<BatteryState> = broadcasts(IntentFilter(Intent.ACTION_BATTERY_CHANGED)) { intent ->
        intent?.let(::batteryOf)
    }.filterNotNull()

    /** When the next alarm clock rings, in epoch milliseconds, or null when none is set. */
    fun nextAlarm(): Flow<Long?> = broadcasts(IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)) {
        context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime
    }

    /** Emits [read] once at once, then on every matching broadcast. */
    private fun <T> broadcasts(filter: IntentFilter, read: (Intent?) -> T?): Flow<T?> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(read(intent))
            }
        }
        // A sticky broadcast hands its last intent back from the registration itself.
        val sticky = context.registerReceiver(receiver, filter, notExported())
        trySend(read(sticky))
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private fun batteryOf(intent: Intent): BatteryState? =
        BatteryReading.of(intent)?.let { BatteryState(percent = it.percent, charging = it.isCharging) }
}

/** Only the system sends these. The flag exists from Android 13; before it, 0 is the same here. */
private fun notExported(): Int =
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) Context.RECEIVER_NOT_EXPORTED else 0
