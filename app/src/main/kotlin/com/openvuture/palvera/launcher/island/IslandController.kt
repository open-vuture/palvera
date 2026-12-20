package com.openvuture.palvera.launcher.island

import android.content.Context
import android.os.SystemClock
import com.openvuture.palvera.data.IslandSettings
import com.openvuture.palvera.launcher.NowPlaying
import com.openvuture.palvera.launcher.PalveraNotificationListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Sources are collected only while switched on, so an unused one costs nothing. */
@OptIn(ExperimentalCoroutinesApi::class)
class IslandController(
    context: Context,
    private val scope: CoroutineScope,
    private val settings: Flow<IslandSettings>,
    private val nowPlaying: Flow<NowPlaying?>,
) {

    private val media = MediaIslandSource()
    private val battery = BatteryIslandSource(context)
    private val alarms = AlarmIslandSource(context)
    private val notifications = NotificationIslandSource(context)

    private val model = MutableStateFlow(IslandModel())

    private var arrivalsSeen = 0
    private var arrivedAt = 0L

    val state: StateFlow<IslandState> = model
        .map { current ->
            if (current.arrivals != arrivalsSeen) {
                arrivalsSeen = current.arrivals
                arrivedAt = SystemClock.elapsedRealtime()
            }
            current.toState(arrivedAt)
        }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, IslandState.Hidden)

    fun start() {
        scope.launch { collectSources() }
    }

    fun toggleExpanded() {
        model.update { it.toggled() }
    }

    /** A tap outside the open panel closes it; the page stays where it is. */
    fun dismiss() {
        model.update { it.closed() }
    }

    /** Plus one is the next page, minus one the previous. */
    fun turnPage(step: Int) {
        model.update { it.turned(step) }
    }

    fun swipeAway(key: String) {
        model.update { it.swipedAway(key) }
    }

    /** Called on unlock. */
    fun unmuteAll() {
        model.update { it.unmuted() }
    }

    /** collectLatest tears all sources down and rebuilds on any set change. */
    private suspend fun collectSources() {
        settings.map { it.activeSources() }.distinctUntilChanged().collectLatest { active ->
            model.update { it.retaining(active) }

            coroutineScope {
                if (IslandSourceKind.Media in active) {
                    // Only while the app still shows its player: a session can outlive both player and app.
                    val withPlayer = combine(nowPlaying, PalveraNotificationListener.mediaPackages) { playing, players ->
                        // Unknown players (listener not connected) keep the track rather than drop it.
                        playing?.takeIf { players == null || it.packageName in players }
                    }
                    launch { media.observe(withPlayer).collectInto(IslandSourceKind.Media) }
                }
                if (IslandSourceKind.Charging in active) {
                    launch { battery.observe().collectInto(IslandSourceKind.Charging) }
                }
                if (IslandSourceKind.Alarm in active) {
                    launch { alarms.observe().collectInto(IslandSourceKind.Alarm) }
                }
                if (IslandSourceKind.Notification in active) {
                    launch { notifications.observe().collect { latest -> model.update { it.acceptNotifications(latest) } } }
                }
            }
        }
    }

    private suspend fun Flow<IslandEvent?>.collectInto(kind: IslandSourceKind) {
        collect { event -> model.update { it.accept(kind, event) } }
    }
}
