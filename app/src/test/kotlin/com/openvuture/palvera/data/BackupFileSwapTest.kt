package com.openvuture.palvera.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupFileSwapTest {

    @get:Rule
    val temporary = TemporaryFolder()

    private val directories = listOf("wallpapers", "fonts")

    private fun phoneWithLibrary(): BackupFileSwap {
        val filesDir = temporary.root
        filesDir.resolve("wallpapers").mkdirs()
        filesDir.resolve("wallpapers/old.jpg").writeText("old")
        val swap = BackupFileSwap(filesDir, directories)
        swap.freshStaging().resolve("wallpapers").mkdirs()
        swap.staging.resolve("wallpapers/new.jpg").writeText("new")
        return swap
    }

    @Test
    fun `a committed swap leaves only the imported library`() {
        val swap = phoneWithLibrary()
        swap.swapIn()
        swap.commit()
        assertEquals(listOf("new.jpg"), temporary.root.resolve("wallpapers").list()!!.toList())
        // Not in the archive: imported as empty, as the settings say.
        assertEquals(emptyList<String>(), temporary.root.resolve("fonts").list()!!.toList())
        assertFalse(temporary.root.resolve("backup-previous").exists())
        assertFalse(swap.staging.exists())
    }

    @Test
    fun `a rolled back swap restores this phone's library`() {
        val swap = phoneWithLibrary()
        swap.swapIn()
        swap.rollBack()
        assertEquals(listOf("old.jpg"), temporary.root.resolve("wallpapers").list()!!.toList())
        assertFalse(temporary.root.resolve("backup-previous").exists())
    }

    @Test
    fun `an import the process did not finish is undone on the next start`() {
        val swap = phoneWithLibrary()
        swap.swapIn()
        BackupFileSwap(temporary.root, directories).recover()
        assertEquals(listOf("old.jpg"), temporary.root.resolve("wallpapers").list()!!.toList())
    }

    @Test
    fun `a committed import whose clean up was cut short is kept on the next start`() {
        val swap = phoneWithLibrary()
        swap.swapIn()
        temporary.root.resolve("backup-committed").createNewFile()
        BackupFileSwap(temporary.root, directories).recover()
        assertEquals(listOf("new.jpg"), temporary.root.resolve("wallpapers").list()!!.toList())
        assertFalse(temporary.root.resolve("backup-previous").exists())
    }
}
