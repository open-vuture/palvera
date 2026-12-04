package com.openvuture.palvera.launcher.island

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Only transitions (plug in, unplug, full) are news; the percentage only fills the resting capsule. */
class BatteryIslandSource(private val context: Context) {

    fun observe(): Flow<IslandEvent?> = callbackFlow {
        var previous: BatteryReading? = null

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val reading = BatteryReading.of(intent ?: return) ?: return
                val event = batteryEvent(reading, previous)
                previous = reading
                trySend(event)
            }
        }

        // ACTION_BATTERY_CHANGED is sticky: registration returns the current state at once.
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        sticky?.let { intent ->
            BatteryReading.of(intent)?.let { reading ->
                previous = reading
                // Compared to itself so an already-charging phone gets the resting capsule, not a notice.
                trySend(batteryEvent(reading, reading))
            }
        }

        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

}

/** One reading of the battery, already divided out of the raw level and scale. */
data class BatteryReading(
    val percent: Int,
    val status: Int,
    val plugged: Int,
) {
    /** The cable, not the status: a full battery on a charger still reports `FULL`, not `CHARGING`. */
    val isPluggedIn: Boolean get() = plugged != 0

    val isFull: Boolean
        get() = status == BatteryManager.BATTERY_STATUS_FULL || percent >= FULL_PERCENT

    /** What the status alone says: charging, or full on the charger. */
    val isCharging: Boolean
        get() = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    companion object {
        private const val FULL_PERCENT = 100

        /** The reading in a battery broadcast, or null when it carries no usable level. */
        fun of(intent: Intent): BatteryReading? {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) return null

            return BatteryReading(
                percent = (level * FULL_PERCENT / scale).coerceIn(0, FULL_PERCENT),
                status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN),
                plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
            )
        }
    }
}

/** Pure for tests; same reading as [previous] means nothing changed. */
fun batteryEvent(reading: BatteryReading, previous: BatteryReading?): IslandEvent? {
    val wasPluggedIn = previous?.isPluggedIn ?: false
    val wasFull = previous?.isFull ?: false

    val presence = when {
        // Plug-in and full are news that then stays: widen, then settle to the charging state.
        reading.isPluggedIn && !wasPluggedIn -> IslandPresence.Arriving
        reading.isPluggedIn && reading.isFull && !wasFull -> IslandPresence.Arriving

        // A cable coming out leaves nothing behind, so it passes through and the island is done.
        !reading.isPluggedIn && wasPluggedIn -> IslandPresence.Passing

        // Percentage climbing is not news: update the resting capsule in place.
        reading.isPluggedIn -> IslandPresence.Standing

        else -> return null
    }

    return IslandEvent(
        source = IslandSourceKind.Charging,
        // One key for the whole source, or every percent would queue behind the last.
        key = KEY,
        presence = presence,
        content = IslandContent.Charging(
            percent = reading.percent,
            isCharging = reading.isPluggedIn && !reading.isFull,
            isFull = reading.isFull,
        ),
    )
}

private const val KEY = "battery"

