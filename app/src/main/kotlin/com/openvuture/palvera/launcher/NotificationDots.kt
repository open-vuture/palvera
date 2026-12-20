package com.openvuture.palvera.launcher

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

/** [dotKey]s of apps with a notification worth a dot; reads the shade only while collected. */
fun notifiedPackages(): Flow<Set<String>> =
    PalveraNotificationListener.posted
        // A running timer is a page in the island, not a notification waiting to be read.
        .map { posted -> posted.filterNot { it.isTimer }.mapTo(HashSet()) { dotKey(it.packageName, it.profileSerial) } }
        .distinctUntilChanged()
        .onStart { PalveraNotificationListener.setWanted(true) }
        .onCompletion { PalveraNotificationListener.setWanted(false) }
        // The first reader reads the shade over binder; never on the main thread.
        .flowOn(Dispatchers.Default)

/** Package and profile, so a work app's notification does not dot the personal app too. */
fun dotKey(packageName: String, profileSerial: Long): String = "$packageName@$profileSerial"

/** The [dotKey] of a component key (`package/activity@profile`). */
fun dotKeyOf(componentKey: String): String =
    dotKey(componentKey.substringBefore('/'), componentKey.substringAfterLast('@').toLongOrNull() ?: 0L)
