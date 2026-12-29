package com.openvuture.palvera.launcher.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseCheckTest {

    @Test
    fun `a higher patch, minor or major is newer`() {
        assertTrue(ReleaseCheck.isNewer("0.6.1", "0.6.0"))
        assertTrue(ReleaseCheck.isNewer("0.7.0", "0.6.9"))
        assertTrue(ReleaseCheck.isNewer("1.0.0", "0.12.3"))
    }

    @Test
    fun `numbers compare as numbers, not text`() {
        assertTrue(ReleaseCheck.isNewer("0.10.0", "0.9.0"))
    }

    @Test
    fun `the same or an older version is not newer`() {
        assertFalse(ReleaseCheck.isNewer("0.6.1", "0.6.1"))
        assertFalse(ReleaseCheck.isNewer("0.6.0", "0.6.1"))
    }

    @Test
    fun `a debug suffix on the installed build is ignored`() {
        assertFalse(ReleaseCheck.isNewer("0.6.1", "0.6.1-debug"))
        assertTrue(ReleaseCheck.isNewer("0.7.0", "0.6.1-debug"))
    }

    @Test
    fun `an unreadable version is never newer`() {
        assertFalse(ReleaseCheck.isNewer("latest", "0.6.1"))
        assertFalse(ReleaseCheck.isNewer("0.7.0", "dev"))
    }

    @Test
    fun `the release's own APK is picked by name`() {
        val assets = listOf(
            ReleaseAsset("palvera-0.6.0.apk", "https://github.com/a/palvera-0.6.0.apk", null),
            ReleaseAsset("palvera-0.7.0.apk", "https://github.com/a/palvera-0.7.0.apk", null),
        )
        assertEquals("palvera-0.7.0.apk", ReleaseCheck.pickApk("0.7.0", assets)?.name)
    }

    @Test
    fun `the F-Droid build beside it is never offered`() {
        val fdroid = ReleaseAsset("palvera-0.7.0-fdroid.apk", "https://github.com/f.apk", null)
        val github = ReleaseAsset("palvera-0.7.0.apk", "https://github.com/a.apk", null)
        assertEquals(github, ReleaseCheck.pickApk("0.7.0", listOf(fdroid, github)))
    }

    @Test
    fun `no APK and plain http are not picked`() {
        assertNull(ReleaseCheck.pickApk("0.7.0", listOf(ReleaseAsset("notes.txt", "https://github.com/a/notes.txt", null))))
        assertNull(ReleaseCheck.pickApk("0.7.0", listOf(ReleaseAsset("palvera-0.7.0.apk", "http://github.com/a.apk", null))))
    }

    @Test
    fun `only sha256 digests are read`() {
        val hex = "D037358FA3FDE644D6DA843A244BF2B64D7D5D3717A95AF71CE59EF5FD1E9178"
        assertEquals(hex.lowercase(), ReleaseCheck.sha256Of("sha256:$hex"))
        assertNull(ReleaseCheck.sha256Of("sha512:abc"))
        assertNull(ReleaseCheck.sha256Of("sha256:short"))
    }

    @Test
    fun `a sha256sum line gives its hash`() {
        val hex = "d037358fa3fde644d6da843a244bf2b64d7d5d3717a95af71ce59ef5fd1e9178"
        assertEquals(hex, ReleaseCheck.sha256Line("$hex  palvera-0.6.2-release.apk\n"))
        assertNull(ReleaseCheck.sha256Line("not a hash"))
    }
}
