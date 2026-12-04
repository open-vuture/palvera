package com.openvuture.palvera

import org.junit.Assert.assertEquals
import org.junit.Test

/** Smoke test so verify-full.sh has something to run; replace once real logic exists. */
class PackagingTest {

    @Test
    fun `application id matches the published package`() {
        assertEquals("com.openvuture.palvera", BuildConfig.APPLICATION_ID.removeSuffix(".debug"))
    }
}
