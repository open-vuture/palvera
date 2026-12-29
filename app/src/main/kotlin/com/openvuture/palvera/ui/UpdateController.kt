package com.openvuture.palvera.ui

import com.openvuture.palvera.BuildConfig
import com.openvuture.palvera.data.UpdateCheckState
import com.openvuture.palvera.launcher.update.InstallOutcome
import com.openvuture.palvera.launcher.update.Release
import com.openvuture.palvera.launcher.update.ReleaseCheck
import com.openvuture.palvera.launcher.update.UpdatePackage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.io.File

/** Where the update card stands between Download and Android's install dialog. */
sealed interface UpdateStep {
    data object Offered : UpdateStep
    data class Downloading(val percent: Int) : UpdateStep
    data class Ready(val apk: File) : UpdateStep

    /** Android's dialog is open or waiting; its answer arrives as an [InstallOutcome]. */
    data class Installing(val apk: File) : UpdateStep
    data object DownloadFailed : UpdateStep
    data object InstallFailed : UpdateStep
}

/** Every six hours at most, on the way home; a downloaded APK never learns of the next version otherwise. */
class UpdateController(
    private val store: UpdateCheckState,
    private val scope: CoroutineScope,
    private val installedVersion: String,
    private val updatePackage: UpdatePackage,
    installOutcomes: Flow<InstallOutcome> = emptyFlow(),
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val latestRelease: suspend () -> Release? = ReleaseCheck::latest,
    /** False where a store updates the app: nothing is asked and nothing offered, whatever the stored switch says. */
    private val isOffered: Boolean = BuildConfig.HAS_UPDATE_CHECK,
) {
    private val _available = MutableStateFlow<String?>(null)

    /** The newer version to tell about, or null. */
    val available: StateFlow<String?> = _available.asStateFlow()

    private val _newest = MutableStateFlow<String?>(null)

    /** A newer version even after Later on it: About keeps offering it. */
    val newest: StateFlow<String?> = _newest.asStateFlow()

    private val _step = MutableStateFlow<UpdateStep>(UpdateStep.Offered)
    val step: StateFlow<UpdateStep> = _step.asStateFlow()

    private val _isEnabled = MutableStateFlow(isOffered && store.isEnabled)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private var checking = false
    private var download: Job? = null
    private var hasCleared = false

    init {
        scope.launch {
            installOutcomes.collect { outcome ->
                // A late answer for a card already dismissed must not mark the next version's card.
                val installing = _step.value as? UpdateStep.Installing ?: return@collect
                _step.value = when (outcome) {
                    InstallOutcome.Cancelled -> UpdateStep.Ready(installing.apk)
                    InstallOutcome.Refused -> UpdateStep.InstallFailed
                }
            }
        }
    }

    fun onHomeVisible() {
        if (!isEnabled.value) return
        publish(store.latestVersion)
        val sinceLastCheck = nowMs() - store.lastCheckMs
        // Updated since (Obtainium, by hand): the stored answer may name this very version, so ask again now.
        val isUpdatedSince = store.checkedWithVersion != installedVersion
        // Negative after the clock was set back: due, or it would wait until the clock catches up.
        if (checking || (!isUpdatedSince && sinceLastCheck in 0 until CHECK_INTERVAL_MS)) return
        checking = true
        scope.launch {
            try {
                // A failed check counts too: no retry on every return home while offline.
                val latest = latestRelease()
                store.lastCheckMs = nowMs()
                store.checkedWithVersion = installedVersion
                if (latest != null) {
                    store.latestVersion = latest.version
                    store.latestApkUrl = latest.apkUrl
                    store.latestApkSha256 = latest.sha256
                }
                publish(store.latestVersion)
            } finally {
                checking = false
            }
        }
    }

    /** Download, then Install; a release without an APK or its SHA-256 leaves only the download page. */
    val canDownload: Boolean get() = store.latestApkUrl != null && store.latestApkSha256 != null

    fun download() {
        val version = _available.value ?: return
        if (download?.isActive == true) return
        val release = Release(version, store.latestApkUrl ?: return, store.latestApkSha256 ?: return)
        _step.value = UpdateStep.Downloading(0)
        download = scope.launch {
            val apk = updatePackage.download(release) { _step.value = UpdateStep.Downloading(it) }
            _step.value = apk?.let { UpdateStep.Ready(it) } ?: UpdateStep.DownloadFailed
            if (apk != null) install()
        }
    }

    fun install() {
        val ready = _step.value as? UpdateStep.Ready ?: return
        _step.value = UpdateStep.Installing(ready.apk)
        scope.launch {
            if (!updatePackage.install(ready.apk)) _step.value = UpdateStep.InstallFailed
        }
    }

    /** Stops a running download; the card stays, so the user can start it again later. */
    fun cancelDownload() = stopDownload()

    fun later() {
        stopDownload()
        // A second tap before the card is gone must not clear the dismissed version.
        store.dismissedVersion = _available.value ?: return
        _available.value = null
    }

    /** From About: the card comes back for a version Later had put away. */
    fun showAgain() {
        if (_newest.value == null) return
        store.dismissedVersion = null
        publish(store.latestVersion)
    }

    fun setEnabled(enabled: Boolean) {
        if (!isOffered) return
        store.isEnabled = enabled
        _isEnabled.value = enabled
        if (enabled) {
            store.lastCheckMs = 0L
            onHomeVisible()
        } else {
            stopDownload()
            _available.value = null
            _newest.value = null
        }
    }

    private fun stopDownload() {
        download?.cancel()
        download = null
        _step.value = UpdateStep.Offered
    }

    private fun publish(latest: String?) {
        // A check still running when the switch went off lands here too.
        if (!isEnabled.value) return
        _newest.value = latest?.takeIf { ReleaseCheck.isNewer(it, installedVersion) }
        val offered = _newest.value?.takeIf { it != store.dismissedVersion }
        // A newer release found while the card still held the last one's APK starts over at Download.
        if (offered != _available.value) stopDownload()
        _available.value = offered
        // Once per start with nothing to offer: an APK left from an earlier update is no use any more.
        if (_available.value == null && !hasCleared) {
            hasCleared = true
            scope.launch { updatePackage.clear() }
        }
    }

    private companion object {
        const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    }
}
