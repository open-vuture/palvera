package com.openvuture.palvera.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class GestureSectionsTest {
    @Test
    fun `every reassignable gesture has exactly one row in the sections`() {
        val listed = GestureSection.entries.flatMap { it.gestures }
        assertEquals(ReassignableGesture.entries.toSet(), listed.toSet())
        assertEquals(listed.size, listed.toSet().size)
    }
}
