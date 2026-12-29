package com.openvuture.palvera.ui

import com.openvuture.palvera.data.UpdateCheckState
import com.openvuture.palvera.launcher.update.InstallOutcome
import com.openvuture.palvera.launcher.update.Release
import com.openvuture.palvera.launcher.update.UpdatePackage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UpdateControllerTest {

    private class FakeState : UpdateCheckState {
        override var isEnabled = true
        override var lastCheckMs = 0L
        override var latestVersion: String? = null
        override var latestApkUrl: String? = null
        override var latestApkSha256: String? = null
        override var checkedWithVersion: String? = null
        override var dismissedVersion: String? = null
    }

    private class FakePackage : UpdatePackage {
        var result: File? = File("palvera-0.7.0.apk")
        var installs = 0
        var installWorks = true
        var cleared = 0
        val progress = listOf(10, 60, 100)
        override suspend fun download(release: Release, onProgress: (Int) -> Unit): File? {
            progress.forEach(onProgress)
            return result
        }
        override suspend fun install(apk: File): Boolean {
            installs++
            return installWorks
        }
        override fun clear() {
            cleared++
        }
    }

    private val day = 24 * 60 * 60 * 1000L
    private val interval = 6 * 60 * 60 * 1000L
    private val state = FakeState()
    private var now = 10 * day
    private var answer: String? = "0.7.0"
    private var asked = 0
    private val apk = FakePackage()
    private val outcomes = MutableSharedFlow<InstallOutcome>(extraBufferCapacity = 1)

    private fun controller(installed: String = "0.6.1", isOffered: Boolean = true) = UpdateController(
        store = state,
        scope = CoroutineScope(Dispatchers.Unconfined),
        installedVersion = installed,
        updatePackage = apk,
        installOutcomes = outcomes,
        nowMs = { now },
        latestRelease = { asked++; answer?.let { Release(it, "https://example.org/palvera-$it.apk", "a".repeat(64)) } },
        isOffered = isOffered,
    )

    @Test
    fun `a store build never asks, not even when switched on`() {
        val update = controller(isOffered = false)
        update.onHomeVisible()
        update.setEnabled(true)
        assertEquals(0, asked)
        assertFalse(update.isEnabled.value)
        assertNull(update.available.value)
    }

    @Test
    fun `a newer release is announced`() {
        val update = controller()
        update.onHomeVisible()
        assertEquals("0.7.0", update.available.value)
    }

    @Test
    fun `the same version is not announced`() {
        val update = controller(installed = "0.7.0")
        update.onHomeVisible()
        assertNull(update.available.value)
    }

    @Test
    fun `GitHub is asked at most every six hours, failed or not`() {
        answer = null
        val update = controller()
        update.onHomeVisible()
        now += interval / 2
        update.onHomeVisible()
        assertEquals(1, asked)
        now += interval
        update.onHomeVisible()
        assertEquals(2, asked)
    }

    @Test
    fun `a clock set back makes the check due`() {
        state.lastCheckMs = now + 5 * day
        controller().onHomeVisible()
        assertEquals(1, asked)
    }

    @Test
    fun `later keeps this version quiet but not the next`() {
        val update = controller()
        update.onHomeVisible()
        update.later()
        update.later()
        assertEquals("0.7.0", state.dismissedVersion)
        update.onHomeVisible()
        assertNull(update.available.value)
        answer = "0.8.0"
        now += 2 * day
        update.onHomeVisible()
        assertEquals("0.8.0", update.available.value)
    }

    @Test
    fun `switched off, nothing is asked or shown`() {
        state.isEnabled = false
        val update = controller()
        update.onHomeVisible()
        assertEquals(0, asked)
        assertNull(update.available.value)
    }

    @Test
    fun `switched on again, it asks at once`() {
        val update = controller()
        update.onHomeVisible()
        update.setEnabled(false)
        assertNull(update.available.value)
        update.setEnabled(true)
        assertEquals(2, asked)
        assertEquals("0.7.0", update.available.value)
    }

    @Test
    fun `download hands the APK to the installer`() {
        val update = controller()
        update.onHomeVisible()
        assertTrue(update.canDownload)
        update.download()
        assertEquals(1, apk.installs)
        assertTrue(update.step.value is UpdateStep.Installing)
        update.install()
        assertEquals(1, apk.installs)
    }

    @Test
    fun `cancel in Android's dialog brings Install back`() {
        val update = controller()
        update.onHomeVisible()
        update.download()
        outcomes.tryEmit(InstallOutcome.Cancelled)
        assertTrue(update.step.value is UpdateStep.Ready)
        update.install()
        assertEquals(2, apk.installs)
    }

    @Test
    fun `cancel during the download keeps the card`() {
        val update = controller()
        update.onHomeVisible()
        update.cancelDownload()
        assertEquals("0.7.0", update.available.value)
        assertNull(state.dismissedVersion)
    }

    @Test
    fun `a newer release starts over at Download`() {
        val update = controller()
        update.onHomeVisible()
        update.download()
        outcomes.tryEmit(InstallOutcome.Cancelled)
        answer = "0.7.1"
        now += 2 * day
        update.onHomeVisible()
        assertEquals("0.7.1", update.available.value)
        assertEquals(UpdateStep.Offered, update.step.value)
    }

    @Test
    fun `a late answer does not mark a dismissed card`() {
        val update = controller()
        update.onHomeVisible()
        update.download()
        update.later()
        outcomes.tryEmit(InstallOutcome.Refused)
        assertEquals(UpdateStep.Offered, update.step.value)
    }

    @Test
    fun `a failed download offers to try again`() {
        apk.result = null
        val update = controller()
        update.onHomeVisible()
        update.download()
        assertEquals(UpdateStep.DownloadFailed, update.step.value)
        assertEquals(0, apk.installs)
    }

    @Test
    fun `a refused install points to the download page`() {
        val update = controller()
        update.onHomeVisible()
        update.download()
        outcomes.tryEmit(InstallOutcome.Refused)
        assertEquals(UpdateStep.InstallFailed, update.step.value)
    }

    @Test
    fun `a release without an APK or digest cannot be downloaded`() {
        val update = UpdateController(
            store = state,
            scope = CoroutineScope(Dispatchers.Unconfined),
            installedVersion = "0.6.1",
            updatePackage = apk,
            latestRelease = { Release("0.7.0", null, null) },
        )
        update.onHomeVisible()
        assertFalse(update.canDownload)
        update.download()
        assertEquals(UpdateStep.Offered, update.step.value)
    }

    @Test
    fun `turning the check off keeps the version for later`() {
        val update = controller()
        update.onHomeVisible()
        update.setEnabled(false)
        assertNull(state.dismissedVersion)
    }

    @Test
    fun `old APKs go once there is nothing to offer`() {
        val update = controller(installed = "0.7.0")
        update.onHomeVisible()
        update.onHomeVisible()
        assertEquals(1, apk.cleared)
    }

    @Test
    fun `About keeps a dismissed version and brings its card back`() {
        val update = controller()
        update.onHomeVisible()
        update.later()
        assertNull(update.available.value)
        assertEquals("0.7.0", update.newest.value)
        update.showAgain()
        assertEquals("0.7.0", update.available.value)
    }

    @Test
    fun `About shows nothing that is not newer, and showAgain does nothing then`() {
        val update = controller(installed = "0.7.0")
        update.onHomeVisible()
        assertNull(update.newest.value)
        update.showAgain()
        assertNull(update.available.value)
    }

    @Test
    fun `switched off, About shows no new version`() {
        val update = controller()
        update.onHomeVisible()
        update.setEnabled(false)
        assertNull(update.newest.value)
    }

    @Test
    fun `an update from elsewhere makes the check due at once`() {
        controller(installed = "0.6.2").onHomeVisible()
        assertEquals(1, asked)
        now += interval / 4
        controller(installed = "0.6.2").onHomeVisible()
        assertEquals(1, asked)
        val updated = controller(installed = "0.7.0")
        updated.onHomeVisible()
        assertEquals(2, asked)
    }
}
