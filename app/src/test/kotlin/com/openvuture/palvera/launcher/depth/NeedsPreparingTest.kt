package com.openvuture.palvera.launcher.depth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NeedsPreparingTest {

    @Test
    fun `a new picture needs the model`() =
        assertTrue(needsPreparing(hasNoSubject = false, hasMask = false, hasMaps = false, wantMaps = false))

    @Test
    fun `a picture without a subject never counts`() =
        assertFalse(needsPreparing(hasNoSubject = true, hasMask = false, hasMaps = false, wantMaps = true))

    @Test
    fun `a mask is enough while the outline is off`() =
        assertFalse(needsPreparing(hasNoSubject = false, hasMask = true, hasMaps = false, wantMaps = false))

    @Test
    fun `with the outline on a mask without maps still counts`() =
        assertTrue(needsPreparing(hasNoSubject = false, hasMask = true, hasMaps = false, wantMaps = true))

    @Test
    fun `mask and maps are done`() =
        assertFalse(needsPreparing(hasNoSubject = false, hasMask = true, hasMaps = true, wantMaps = true))
}
