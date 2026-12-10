package com.openvuture.palvera.ui.onboarding

import com.openvuture.palvera.data.FirstStartRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirstStartFlowTest {

    private val nothingDone = FirstStartFacts(
        isHomeApp = false,
        isLiveWallpaperOn = false,
        hasContactsAccess = false,
        canNotify = false,
        isAlphabetOn = false,
        hasCornerButton = true,
    )
    private val neverRan = FirstStartRecord(tourDone = null, lastSeenVersion = 0)

    @Test
    fun `a fresh install opens on the welcome card, counting the three questions`() {
        val screen = firstScreenOnStart(neverRan, isFreshInstall = true, versionCode = 20, facts = nothingDone)

        assertEquals(
            FirstStartScreen.Setup(
                SetupStep.Welcome,
                listOf(SetupStep.HomeRole, SetupStep.LiveWallpaper, SetupStep.Contacts, SetupStep.Notifications),
            ),
            screen,
        )
    }

    @Test
    fun `an update from a build without a first start shows only the update note`() {
        val screen = firstScreenOnStart(neverRan, isFreshInstall = false, versionCode = 20, facts = nothingDone)

        assertEquals(FirstStartScreen.UpdateNote, screen)
    }

    @Test
    fun `the update note shows once per version`() {
        val seen = FirstStartRecord(tourDone = true, lastSeenVersion = 20)

        assertEquals(FirstStartScreen.None, firstScreenOnStart(seen, false, versionCode = 20, facts = nothingDone))
        assertEquals(FirstStartScreen.UpdateNote, firstScreenOnStart(seen, false, versionCode = 21, facts = nothingDone))
    }

    @Test
    fun `a question already answered is neither asked nor counted`() {
        val homeAlready = nothingDone.copy(isHomeApp = true)

        assertEquals(listOf(SetupStep.LiveWallpaper, SetupStep.Contacts, SetupStep.Notifications), setupStart(homeAlready).permissionSteps)
        assertEquals(SetupStep.LiveWallpaper, nextSetupStep(SetupStep.Hand, homeAlready))
    }

    @Test
    fun `the three choices follow the welcome card, are always shown and lead back the same way`() {
        val everythingDone = nothingDone.copy(isHomeApp = true, isLiveWallpaperOn = true, hasContactsAccess = true, canNotify = true)

        assertEquals(SetupStep.Theme, nextSetupStep(SetupStep.Welcome, everythingDone))
        assertEquals(SetupStep.Icons, nextSetupStep(SetupStep.Theme, everythingDone))
        assertEquals(SetupStep.Hand, nextSetupStep(SetupStep.Icons, everythingDone))
        assertNull(nextSetupStep(SetupStep.Hand, everythingDone))
        assertEquals(SetupStep.Icons, previousSetupStep(SetupStep.Hand, everythingDone))
        assertEquals(SetupStep.Welcome, previousSetupStep(SetupStep.Theme, everythingDone))
        assertNull(previousSetupStep(SetupStep.Welcome, everythingDone))
    }

    @Test
    fun `a relaunch resumes on the card that was showing, past a question Android answered`() {
        val onHome = FirstStartScreen.Setup(SetupStep.HomeRole, listOf(SetupStep.HomeRole, SetupStep.LiveWallpaper, SetupStep.Contacts, SetupStep.Notifications))
        val record = neverRan.copy(progress = onHome.toProgress())

        assertEquals(
            onHome.copy(step = SetupStep.LiveWallpaper),
            firstScreenOnStart(record, isFreshInstall = false, versionCode = 20, facts = nothingDone.copy(isHomeApp = true)),
        )
        assertEquals(onHome, resume(onHome.toProgress()!!, nothingDone))
    }

    @Test
    fun `a relaunch on a choice card stays there, and an older build's line still resumes`() {
        val everythingDone = nothingDone.copy(isHomeApp = true, isLiveWallpaperOn = true, hasContactsAccess = true, canNotify = true)

        assertEquals(FirstStartScreen.Setup(SetupStep.Icons, listOf(SetupStep.HomeRole)), resume("setup:Icons:HomeRole", everythingDone))
        assertEquals(
            FirstStartScreen.Setup(SetupStep.Welcome, listOf(SetupStep.HomeRole, SetupStep.LiveWallpaper, SetupStep.Contacts, SetupStep.Notifications)),
            resume("setup:Welcome:HomeRole,LiveWallpaper,Contacts,Notifications", nothingDone),
        )
        assertEquals(SetupStep.Hand, previousSetupStep(SetupStep.HomeRole, nothingDone))
    }

    @Test
    fun `a progress line from before the notifications card counts that card too`() {
        val resumed = resume("setup:Contacts:HomeRole,LiveWallpaper,Contacts", nothingDone)
        assertEquals(
            FirstStartScreen.Setup(SetupStep.Contacts, listOf(SetupStep.HomeRole, SetupStep.LiveWallpaper, SetupStep.Contacts, SetupStep.Notifications)),
            resumed,
        )
    }

    @Test
    fun `the setup ends after its last card`() {
        assertEquals(SetupStep.Notifications, nextSetupStep(SetupStep.Contacts, nothingDone))
        assertNull(nextSetupStep(SetupStep.Notifications, nothingDone))
    }

    @Test
    fun `the tour leaves out the button once it is hidden, and keeps the alphabet either way`() {
        val facts = nothingDone.copy(isAlphabetOn = true, hasCornerButton = false)

        assertEquals(TourStep.SwipeUp, nextTourStep(null, facts))
        assertEquals(TourStep.Alphabet, nextTourStep(TourStep.HoldToEdit, facts))
        assertNull(nextTourStep(TourStep.Gestures, facts))
    }

    @Test
    fun `without network access the last question asks for it`() {
        val noNetwork = nothingDone.copy(hasNetwork = false)
        val screen = firstScreenOnStart(neverRan, isFreshInstall = true, versionCode = 20, facts = noNetwork) as FirstStartScreen.Setup

        assertEquals(SetupStep.Network, screen.permissionSteps.last())
        assertEquals(SetupStep.Network, nextSetupStep(SetupStep.Notifications, noNetwork))
        assertNull(nextSetupStep(SetupStep.Notifications, nothingDone))
    }
}
