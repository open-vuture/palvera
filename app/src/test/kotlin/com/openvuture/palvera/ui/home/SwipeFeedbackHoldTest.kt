package com.openvuture.palvera.ui.home

import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext

/** Only the synchronous steps: the fades never run, so what each call leaves behind is visible. */
class SwipeFeedbackHoldTest {

    private object NeverRuns : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = Unit
    }

    private val state = SwipeFeedbackState(CoroutineScope(Job() + NeverRuns))
    private val here = Offset(10f, 20f)

    @Test
    fun `a hold keeps two rings and marks itself held`() {
        state.countTap(here, 1)
        state.hold(here)
        assertTrue(state.held)
        assertEquals(2, state.taps)
        assertEquals(1f, state.tapStrength)
    }

    @Test
    fun `a tap right after a hold leaves no large ring behind`() {
        state.hold(here)
        state.release()
        state.countTap(here, 3)
        assertFalse(state.held)
        assertEquals(0f, state.holdGrow)
    }

    @Test
    fun `release without a hold changes nothing`() {
        state.countTap(here, 2)
        state.release()
        assertEquals(2, state.taps)
        assertEquals(here, state.tapAt)
    }

    @Test
    fun `dropping the taps leaves a running hold alone`() {
        state.hold(here)
        state.dropTaps()
        assertTrue(state.held)
    }

    @Test
    fun `a second hold while held does not restart it`() {
        state.hold(here)
        state.hold(Offset(99f, 99f))
        assertEquals(here, state.tapAt)
    }

    @Test
    fun `reset clears the hold`() {
        state.hold(here)
        state.reset()
        assertFalse(state.held)
        assertEquals(0f, state.holdGrow)
        assertEquals(null, state.tapAt)
    }
}
