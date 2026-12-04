package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupArchiveTest {

    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun `a zip is told from a plain settings file and from anything else`() {
        assertEquals(BackupFormat.Archive, BackupArchive.detectFormat(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14)))
        assertEquals(BackupFormat.PlainJson, BackupArchive.detectFormat("\n  {\"format\":1}".toByteArray()))
        assertEquals(BackupFormat.PlainJson, BackupArchive.detectFormat(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), '{'.code.toByte())))
        assertEquals(BackupFormat.Unknown, BackupArchive.detectFormat("hello".toByteArray()))
        assertEquals(BackupFormat.Unknown, BackupArchive.detectFormat(ByteArray(0)))
    }

    @Test
    fun `a plain file must be version 1 and an archive version 2 or later`() {
        BackupArchive.requireVersionFits(BackupFormat.PlainJson, 1)
        BackupArchive.requireVersionFits(BackupFormat.Archive, 2)
        assertRefused { BackupArchive.requireVersionFits(BackupFormat.PlainJson, 2) }
        assertRefused { BackupArchive.requireVersionFits(BackupFormat.Archive, 1) }
        assertRefused { BackupArchive.requireVersionFits(BackupFormat.Unknown, 1) }
    }

    @Test
    fun `entry names inside the library directories are accepted`() {
        assertEquals(BackupEntry.Settings, BackupArchive.requireSafeEntry("settings.json"))
        assertEquals(BackupEntry.LibraryFile("wallpapers", "abc.jpg"), BackupArchive.requireSafeEntry("files/wallpapers/abc.jpg"))
        assertEquals(BackupEntry.LibraryFile("fonts", "id-1/Inter.ttf"), BackupArchive.requireSafeEntry("files/fonts/id-1/Inter.ttf"))
    }

    @Test
    fun `entry names that could leave the staging directory are refused`() {
        listOf(
            "../settings.json",
            "/files/wallpapers/a.jpg",
            "files/wallpapers/../../a.jpg",
            "files/wallpapers/./a.jpg",
            "files//a.jpg",
            "files\\wallpapers\\a.jpg",
            "files/wallpapers/a\u0000.jpg",
            "files/shared_prefs/x.xml",
            "files/wallpapers",
            "files/fonts/a/b/c.ttf",
            "other/wallpapers/a.jpg",
            "",
        ).forEach { name -> assertRefused(name) { BackupArchive.requireSafeEntry(name) } }
    }

    @Test
    fun `half-written copies and old folder links stay out of a backup`() {
        assertTrue(BackupArchive.isCarried("abc.jpg"))
        assertTrue(BackupArchive.isCarried("id/Inter.ttf"))
        assertFalse(BackupArchive.isCarried("abc.source"))
        assertFalse(BackupArchive.isCarried("id/source"))
        assertFalse(BackupArchive.isCarried("id/Inter.part"))
        assertFalse(BackupArchive.isCarried(".hidden"))
    }

    @Test
    fun `an exported archive unpacks to the same files and settings`() {
        val filesDir = temporary.newFolder("files")
        filesDir.resolve("wallpapers").mkdirs()
        filesDir.resolve("wallpapers/abc.jpg").writeText("picture")
        filesDir.resolve("wallpapers/abc.name").writeText("Sea")
        filesDir.resolve("wallpapers/abc.source").writeText("Sea.jpg")
        filesDir.resolve("fonts/id-1").mkdirs()
        filesDir.resolve("fonts/id-1/Inter.ttf").writeText("font")
        filesDir.resolve("shared_prefs").mkdirs()
        filesDir.resolve("shared_prefs/other.xml").writeText("not carried")

        val archive = ByteArrayOutputStream().also { BackupArchive.write(it, "{\"values\":{}}", filesDir) }.toByteArray()
        val staging = temporary.newFolder("staging")
        val settings = BackupArchive.extract(ByteArrayInputStream(archive), staging)

        assertEquals("{\"values\":{}}", settings)
        assertEquals("picture", staging.resolve("wallpapers/abc.jpg").readText())
        assertEquals("Sea", staging.resolve("wallpapers/abc.name").readText())
        assertEquals("font", staging.resolve("fonts/id-1/Inter.ttf").readText())
        assertFalse(staging.resolve("wallpapers/abc.source").exists())
        assertFalse(staging.resolve("shared_prefs").exists())
    }

    @Test
    fun `an archive with a traversing entry is refused before it writes outside`() {
        val archive = zipOf("settings.json" to "{}", "files/wallpapers/../../evil.txt" to "x")
        val staging = temporary.newFolder("staging")
        assertRefused { BackupArchive.extract(ByteArrayInputStream(archive), staging) }
        assertFalse(temporary.root.resolve("evil.txt").exists())
    }

    @Test
    fun `an archive without settings is refused`() {
        val archive = zipOf("files/wallpapers/a.jpg" to "x")
        assertRefused { BackupArchive.extract(ByteArrayInputStream(archive), temporary.newFolder("staging")) }
    }

    @Test
    fun `a library naming a picture the archive lacks is refused with the missing id`() {
        val staging = stagedWallpapers("a.jpg")
        val entries = setOf(WallpaperEntry("a").encode(0), WallpaperEntry("b").encode(1))

        assertEquals(listOf("b"), missingIds(entries, staging))
    }

    @Test
    fun `a video needs its still and the video itself`() {
        val staging = stagedWallpapers("v.jpg")
        val video = WallpaperEntry("v", kind = WallpaperKind.Live).encode(0)
        assertEquals(listOf("v"), missingIds(setOf(video), staging))

        staging.resolve("wallpapers/v.mp4").writeText("x")
        assertEquals(null, missingIds(setOf(video), staging))
    }

    @Test
    fun `a complete library and settings without a library pass`() {
        val staging = stagedWallpapers("a.jpg")
        assertEquals(null, missingIds(setOf(WallpaperEntry("a").encode(0)), staging))
        BackupArchive.requireLibraryComplete(emptyMap(), staging)
    }

    @Test
    fun `an id that climbs out of the directory never counts as present`() {
        val staging = stagedWallpapers("a.jpg")
        assertEquals(listOf("../wallpapers/a"), missingIds(setOf(WallpaperEntry("../wallpapers/a").encode(0)), staging))
    }

    private fun stagedWallpapers(vararg names: String) = temporary.newFolder("staging").also { staging ->
        staging.resolve("wallpapers").mkdirs()
        names.forEach { staging.resolve("wallpapers/$it").writeText("x") }
    }

    private fun missingIds(entries: Set<String>, staging: java.io.File): List<String>? = try {
        BackupArchive.requireLibraryComplete(mapOf("wallpaper_entries" to entries), staging)
        null
    } catch (e: BackupIncompleteException) {
        e.missingIds
    }

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun assertRefused(what: String = "", block: () -> Unit) {
        val refused = try {
            block()
            false
        } catch (e: IllegalArgumentException) {
            true
        }
        assertTrue("expected a refusal $what", refused)
    }
}
