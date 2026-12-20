package com.openvuture.palvera.launcher.island

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePresenceTest {

    @Test
    fun recreatedHomeStaysInFrontWhenTheOldInstanceStopsLast() {
        HomePresence.log = {}
        val old = Any()
        val new = Any()
        HomePresence.onHomeShown(old)
        HomePresence.onHomeShown(new)
        HomePresence.onHomeHidden(old)
        assertTrue(HomePresence.atHome.value)

        HomePresence.onHomeHidden(new)
        assertFalse(HomePresence.atHome.value)
    }

    @Test
    fun theShadeTakingFocusPutsSystemUiOverHome() {
        HomePresence.log = {}
        val home = Any()
        HomePresence.onStatusBarShown(false)
        HomePresence.onHomeShown(home)
        HomePresence.onHomeResumed(home)
        assertFalse("not covered before the first focus", HomePresence.systemUiOver.value)
        HomePresence.onHomeFocus(home, true)

        HomePresence.onHomeFocus(home, false)
        assertTrue(HomePresence.systemUiOver.value)

        HomePresence.onHomeFocus(home, true)
        assertFalse(HomePresence.systemUiOver.value)

        HomePresence.onStatusBarShown(true)
        assertTrue(HomePresence.systemUiOver.value)
        HomePresence.onStatusBarShown(false)
        HomePresence.onHomePaused(home)
        HomePresence.onHomeHidden(home)
    }

    @Test
    fun leavingHomeIsNotSystemUi() {
        HomePresence.log = {}
        val home = Any()
        HomePresence.onStatusBarShown(false)
        HomePresence.onHomeShown(home)
        HomePresence.onHomeResumed(home)
        HomePresence.onHomeFocus(home, true)

        HomePresence.onHomePaused(home)
        HomePresence.onHomeFocus(home, false)
        assertFalse(HomePresence.systemUiOver.value)

        HomePresence.onHomeHidden(home)
        assertFalse(HomePresence.systemUiOver.value)
    }
}
