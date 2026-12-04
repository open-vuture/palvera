package com.openvuture.palvera.data

import java.io.File
import java.io.IOException

/** Swaps in an imported library atomically; recover() finishes a swap interrupted by process death. */
class BackupFileSwap(private val filesDir: File, private val directories: List<String> = BackupArchive.CARRIED_DIRECTORIES) {

    val staging: File get() = File(filesDir, STAGING)
    private val previous: File get() = File(filesDir, PREVIOUS)
    // Beside `previous`, not in it: deleting `previous` could take the mark before the old copies.
    private val committedMark: File get() = File(filesDir, COMMITTED_MARK)

    fun freshStaging(): File {
        staging.deleteRecursively()
        if (!staging.mkdirs()) throw IOException("cannot create ${staging.path}")
        return staging
    }

    fun discardStaging() {
        staging.deleteRecursively()
    }

    /** Moves the staged directories in; on any failure everything is put back and [IOException] thrown. */
    fun swapIn() {
        settlePrevious()
        if (!previous.mkdirs()) throw IOException("cannot create ${previous.path}")
        try {
            for (name in directories) {
                val current = File(filesDir, name)
                // Created when missing, so every directory moves aside and a roll back knows all of them.
                if (!current.isDirectory && !current.mkdirs()) throw IOException("cannot create ${current.path}")
                if (!current.renameTo(File(previous, name))) throw IOException("cannot move ${current.path} aside")
                val staged = File(staging, name)
                val placed = if (staged.isDirectory) staged.renameTo(current) else current.mkdirs()
                if (!placed) throw IOException("cannot move the imported $name into ${current.path}")
            }
        } catch (e: IOException) {
            rollBack()
            throw e
        }
    }

    fun commit() {
        // Marked first: a process killed while deleting must not read as an import to undo.
        if (!committedMark.createNewFile() && !committedMark.exists()) throw IOException("cannot write ${committedMark.path}")
        previous.deleteRecursively()
        committedMark.delete()
        discardStaging()
    }

    fun rollBack() {
        restorePrevious()
        discardStaging()
    }

    private fun restorePrevious() {
        for (name in directories) {
            val kept = File(previous, name)
            if (!kept.isDirectory) continue
            val current = File(filesDir, name)
            current.deleteRecursively()
            if (!kept.renameTo(current)) throw IOException("cannot restore ${current.path} from ${kept.path}")
        }
        previous.deleteRecursively()
    }

    /** Finishes an import the process did not live through: undone unless it was committed. */
    fun recover() {
        settlePrevious()
        discardStaging()
    }

    /** Leaves no `backup-previous` behind: kept if its import was committed, put back otherwise. */
    private fun settlePrevious() {
        if (previous.exists()) {
            if (committedMark.exists()) previous.deleteRecursively() else restorePrevious()
        }
        committedMark.delete()
    }

    private companion object {
        const val STAGING = "backup-import"
        const val PREVIOUS = "backup-previous"
        const val COMMITTED_MARK = "backup-committed"
    }
}
