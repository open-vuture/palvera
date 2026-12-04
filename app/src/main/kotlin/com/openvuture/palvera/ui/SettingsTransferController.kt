package com.openvuture.palvera.ui

import android.content.Context
import android.os.storage.StorageManager
import android.provider.OpenableColumns
import android.net.Uri
import android.system.ErrnoException
import android.system.OsConstants
import android.util.Log
import androidx.annotation.StringRes
import com.openvuture.palvera.BuildConfig
import com.openvuture.palvera.R
import com.openvuture.palvera.data.BackupArchive
import com.openvuture.palvera.data.BackupFileSwap
import com.openvuture.palvera.data.BackupFormat
import com.openvuture.palvera.data.BackupIncompleteException
import com.openvuture.palvera.data.NotEnoughStorageException
import com.openvuture.palvera.data.BackupSettings
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.data.SettingsBackup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** The file work running now, shown as the turning blossom on its row. */
enum class TransferWork { Export, Import, Reset }

/** Runs SettingsBackup, BackupArchive and BackupFileSwap for export, import and reset. */
class SettingsTransferController(
    context: Context,
    private val store: PalveraStore,
    private val scope: CoroutineScope,
    private val report: (String) -> Unit,
    /** Hands back the app widget ids the replaced layouts held. */
    private val releaseWidgets: (Set<Int>) -> Unit,
    /** Runs a block while no wallpaper or font is added or deleted, around the swap and the settings write. */
    private val withLibrariesLocked: suspend (suspend () -> Set<Int>?) -> Set<Int>? = { block -> block() },
) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val filesDir = appContext.filesDir

    private val runningWork = MutableStateFlow<TransferWork?>(null)

    /** Null while idle; a second export or import is not started while one runs. */
    val running: StateFlow<TransferWork?> = runningWork.asStateFlow()

    /** Writes the settings, wallpapers and fonts to [uri] as one archive. */
    fun export(uri: Uri) {
        if (!runningWork.compareAndSet(null, TransferWork.Export)) return
        scope.launch {
            try {
                exportTo(uri)
            } finally {
                runningWork.value = null
            }
        }
    }

    private suspend fun exportTo(uri: Uri) {
        val written = try {
            val json = store.exportSettings(BuildConfig.VERSION_NAME)
            withContext(Dispatchers.IO) {
                val sound = BackupArchive.withoutDanglingEntries(json, filesDir)
                val output = resolver.openOutputStream(uri, "wt") ?: throw IOException("no output stream for $uri")
                BackupArchive.write(output, sound, filesDir)
            }
            true
        } catch (e: JSONException) {
            Log.w(TAG, "cannot write the settings as JSON", e)
            false
        } catch (e: IOException) {
            Log.w(TAG, "cannot write the backup to $uri", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "no longer allowed to write $uri", e)
            false
        }
        say(if (written) R.string.transfer_exported else R.string.transfer_export_failed)
    }

    /** Checks the whole file before writing; onImported runs after, as the store migrates on reopen. */
    fun import(uri: Uri, onImported: () -> Unit) {
        if (!runningWork.compareAndSet(null, TransferWork.Import)) return
        scope.launch {
            try {
                importAndReport(uri, onImported)
            } finally {
                runningWork.value = null
            }
        }
    }

    private suspend fun importAndReport(uri: Uri, onImported: () -> Unit) {
        val swap = BackupFileSwap(filesDir)
        val released = try {
            // Once the files start to move, a closing screen must not leave them half swapped.
            withContext(NonCancellable) { importFrom(uri, swap) }
        } catch (e: IOException) {
            Log.w(TAG, "cannot read $uri or write its files", e)
            say(if (e.isOutOfSpace()) R.string.transfer_no_storage else R.string.transfer_unreadable)
            return
        } catch (e: SecurityException) {
            Log.w(TAG, "no longer allowed to read $uri", e)
            say(R.string.transfer_unreadable)
            return
        } catch (e: BackupIncompleteException) {
            Log.w(TAG, "$uri misses pictures its settings name", e)
            say(R.string.transfer_incomplete)
            return
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "$uri is not a backup this version can import", e)
            say(R.string.transfer_not_settings)
            return
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { swap.discardStaging() }
        }
        if (released == null) {
            say(R.string.transfer_import_failed)
            return
        }
        releaseWidgets(released)
        onImported()
    }

    /** Returns the app widget ids to release, or null when the settings write was lost (files rolled back). */
    private suspend fun importFrom(uri: Uri, swap: BackupFileSwap): Set<Int>? {
        val (format, backup) = withContext(Dispatchers.IO) {
            requireRoomFor(uri)
            val input = resolver.openInputStream(uri) ?: throw IOException("nothing to read at $uri")
            BufferedInputStream(input).use { stream -> readBackup(stream, swap) }
        }
        BackupArchive.requireVersionFits(format, backup.formatVersion)
        store.requireImportable(backup)
        if (format != BackupFormat.Archive) return store.importSettings(backup)
        withContext(Dispatchers.IO) { BackupArchive.requireLibraryComplete(backup.values.mapKeys { it.key.name }, swap.staging) }
        return withLibrariesLocked { swapInWithSettings(swap, backup) }
    }

    /** Swaps the staged files in and writes the settings; the files go back when the write fails. */
    private suspend fun swapInWithSettings(swap: BackupFileSwap, backup: BackupSettings): Set<Int>? {
        try {
            withContext(Dispatchers.IO) { swap.swapIn() }
        } catch (e: IOException) {
            // swapIn has put this phone's files back already; the settings were not touched.
            Log.w(TAG, "cannot swap the imported files into ${filesDir.path}", e)
            return null
        }
        val released = try {
            store.importSettings(backup)
        } catch (e: IllegalArgumentException) {
            withContext(Dispatchers.IO) { swap.rollBack() }
            throw e
        }
        withContext(Dispatchers.IO) { if (released == null) swap.rollBack() else swap.commit() }
        return released
    }

    /** Detects the format and reads the settings; an archive's files land in the swap's staging directory. */
    private fun readBackup(stream: BufferedInputStream, swap: BackupFileSwap): Pair<BackupFormat, BackupSettings> {
        stream.mark(BackupArchive.HEAD_BYTES)
        val head = ByteArray(BackupArchive.HEAD_BYTES)
        val headLength = stream.readNBytesCompat(head)
        stream.reset()
        return when (val format = BackupArchive.detectFormat(head.copyOf(headLength))) {
            BackupFormat.Archive -> format to SettingsBackup.decode(BackupArchive.extract(stream, swap.freshStaging()))
            BackupFormat.PlainJson -> format to SettingsBackup.decode(stream.readSmall())
            BackupFormat.Unknown -> throw IllegalArgumentException("$format: neither a ZIP nor JSON")
        }
    }

    /** Providers that do not report a size pass; a full disk then shows while unpacking. */
    private fun requireRoomFor(uri: Uri) {
        // The provider's size column: opening a descriptor would make a cloud provider fetch the file twice.
        val size = try {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (column >= 0 && cursor.moveToFirst() && !cursor.isNull(column)) cursor.getLong(column) else UNKNOWN_SIZE
            } ?: UNKNOWN_SIZE
        } catch (e: RuntimeException) {
            // Providers throw what they like here; an unknown size only skips this early check.
            Log.w(TAG, "cannot tell the size of $uri", e)
            UNKNOWN_SIZE
        }
        if (size <= 0) return
        val needed = BackupArchive.requiredFreeBytes(size)
        val free = allocatableBytes()
        if (free < needed) throw NotEnoughStorageException("$needed bytes needed for $uri, $free free")
    }

    /** What the system can hand this app, cached files of other apps it would clear included. */
    private fun allocatableBytes(): Long {
        val storage = appContext.getSystemService(StorageManager::class.java)
        return storage.getAllocatableBytes(storage.getUuidForPath(filesDir))
    }

    /** A write that failed because the disk is full, told from any other read or write failure. */
    private fun IOException.isOutOfSpace(): Boolean =
        this is NotEnoughStorageException ||
            generateSequence<Throwable>(this) { it.cause }.any { it is ErrnoException && it.errno == OsConstants.ENOSPC }

    fun reset() {
        if (!runningWork.compareAndSet(null, TransferWork.Reset)) return
        scope.launch {
            try {
                resetAndReport()
            } finally {
                runningWork.value = null
            }
        }
    }

    private suspend fun resetAndReport() {
        val released = store.resetSettings()
        if (released != null) releaseWidgets(released)
        say(if (released != null) R.string.transfer_reset_done else R.string.transfer_reset_failed)
    }

    private fun say(@StringRes message: Int) = report(appContext.getString(message))

    /** A version 1 settings file is a few kilobytes; anything far larger was picked by mistake and is not read. */
    private fun InputStream.readSmall(): String {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(CHUNK)
        while (true) {
            val read = read(chunk)
            if (read < 0) break
            out.write(chunk, 0, read)
            require(out.size() <= BackupArchive.MAX_SETTINGS_BYTES) { "larger than a settings file" }
        }
        return out.toByteArray().decodeToString()
    }

    /** `readNBytes` is API 33; fills [buffer] as far as the stream goes. */
    private fun InputStream.readNBytesCompat(buffer: ByteArray): Int {
        var filled = 0
        while (filled < buffer.size) {
            val read = read(buffer, filled, buffer.size - filled)
            if (read < 0) break
            filled += read
        }
        return filled
    }

    private companion object {
        const val TAG = "PalveraTransfer"
        const val CHUNK = 8_192
        const val UNKNOWN_SIZE = -1L
    }
}
