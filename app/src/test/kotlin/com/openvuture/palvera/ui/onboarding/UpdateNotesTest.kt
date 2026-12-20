package com.openvuture.palvera.ui.onboarding

import com.openvuture.palvera.data.FirstStartMemory
import com.openvuture.palvera.data.FirstStartRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** After an update: the update note, then the support note, then the network note or nothing. */
class UpdateNotesTest {

    private class MemoryInRam(var record: FirstStartRecord) : FirstStartMemory {
        override fun read() = record
        override fun saveProgress(progress: String?) { record = record.copy(progress = progress) }
        override fun markTourDone() { record = record.copy(tourDone = true) }
        override fun markVersionSeen(versionCode: Int) { record = record.copy(lastSeenVersion = versionCode) }
    }

    private val facts = FirstStartFacts(
        isHomeApp = true,
        isLiveWallpaperOn = true,
        hasContactsAccess = true,
        canNotify = true,
        isAlphabetOn = true,
        hasCornerButton = true,
    )

    private fun updatedFrom(seen: Int) = MemoryInRam(FirstStartRecord(tourDone = true, lastSeenVersion = seen))

    @Test
    fun `the update note leads to the support note, which ends the notes`() {
        val memory = updatedFrom(50)
        val flow = FirstStartController(memory, versionCode = 52)

        flow.onLauncherStarted(isFreshInstall = false, facts)
        assertEquals(FirstStartScreen.UpdateNote, flow.screen.value)

        flow.closeUpdateNote()
        assertEquals(FirstStartScreen.SupportNote, flow.screen.value)
        // Not yet seen: a process death here shows both notes again.
        assertEquals(50, memory.record.lastSeenVersion)

        flow.closeSupportNote(facts)
        assertEquals(FirstStartScreen.None, flow.screen.value)
        assertEquals(52, memory.record.lastSeenVersion)
        assertNull(memory.record.progress)
    }

    @Test
    fun `without network and with the update check on, the network note follows the support note`() {
        val offline = facts.copy(hasNetwork = false, isUpdateCheckOn = true)
        val flow = FirstStartController(updatedFrom(50), versionCode = 52)

        flow.onLauncherStarted(isFreshInstall = false, offline)
        flow.closeUpdateNote()
        flow.closeSupportNote(offline)
        assertEquals(FirstStartScreen.NetworkNote, flow.screen.value)

        flow.closeNetworkNote()
        assertEquals(FirstStartScreen.None, flow.screen.value)
    }

    @Test
    fun `a relaunch on the support note shows both notes again, since the version is not yet seen`() {
        val memory = updatedFrom(50)
        FirstStartController(memory, versionCode = 52).apply {
            onLauncherStarted(isFreshInstall = false, facts)
            closeUpdateNote()
        }

        val relaunched = FirstStartController(memory, versionCode = 52)
        relaunched.onLauncherStarted(isFreshInstall = false, facts)
        assertEquals(FirstStartScreen.UpdateNote, relaunched.screen.value)
    }

    @Test
    fun `a late tap on a note that is already gone changes nothing`() {
        val flow = FirstStartController(updatedFrom(50), versionCode = 52)
        flow.onLauncherStarted(isFreshInstall = false, facts)
        flow.closeUpdateNote()
        flow.closeSupportNote(facts)

        flow.closeUpdateNote()
        flow.closeSupportNote(facts)
        assertEquals(FirstStartScreen.None, flow.screen.value)
    }
}
