package com.openvuture.palvera.launcher.island

import android.content.Context
import com.openvuture.palvera.data.IslandSettings
import com.openvuture.palvera.launcher.NowPlaying
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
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

    val state: StateFlow<IslandState> = model
        .map { it.toState() }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, IslandState.Hidden)

    fun start() {
        scope.launch { collectSources() }
        scope.launch { retireHeadWhenItsTimeIsUp() }
    }

    /** Ignored when there is nothing to open. */
    fun toggleExpanded() {
        model.update { current ->
            if (current.showing == null) current else current.copy(expanded = !current.expanded)
        }
    }

    /** Ignored while closed: the window sees every outside touch and would cut notices short. */
    fun dismiss() {
        model.update { if (it.expanded) it.dropHead() else it }
    }

    /** Notifications leave; standing sources are muted until the next unlock. */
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
                    launch { media.observe(nowPlaying).collectInto(IslandSourceKind.Media) }
                }
                if (IslandSourceKind.Charging in active) {
                    launch { battery.observe().collectInto(IslandSourceKind.Charging) }
                }
                if (IslandSourceKind.Alarm in active) {
                    launch { alarms.observe().collectInto(IslandSourceKind.Alarm) }
                }
                if (IslandSourceKind.Notification in active) {
                    launch { notifications.observe().collectInto(IslandSourceKind.Notification) }
                }
            }
        }
    }

    private suspend fun Flow<IslandEvent?>.collectInto(kind: IslandSourceKind) {
        val queueEvents = { settingsSnapshot.queueEvents }
        collect { event -> model.update { it.accept(kind, event, queueEvents()) } }
    }

    /** Keyed on the head's identity, so each event gets its full window and idle runs no timer. */
    private suspend fun retireHeadWhenItsTimeIsUp() {
        // Opening the panel stops the clock; closing starts a fresh one.
        model.map { it.queue.firstOrNull()?.key to it.expanded }
            .distinctUntilChanged()
            .collectLatest { (key, expanded) ->
                if (key == null) return@collectLatest

                // An opened event never expires under the reader.
                if (expanded) return@collectLatest

                val head = model.value.queue.firstOrNull() ?: return@collectLatest
                val window = windowFor(head, settingsSnapshot.compactSeconds * MILLIS_PER_SECOND)
                    ?: return@collectLatest

                delay(window)
                model.update { it.dropHead() }
            }
    }

    /** Snapshot, so reading settings is never a suspension point on the event path. */
    private var settingsSnapshot: IslandSettings = IslandSettings()

    init {
        scope.launch { settings.collect { settingsSnapshot = it } }
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
