package com.openvuture.palvera.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import com.openvuture.palvera.R
import com.openvuture.palvera.data.FontChoice
import com.openvuture.palvera.data.Settings
import com.openvuture.palvera.launcher.FontImportException
import com.openvuture.palvera.launcher.FontLibrary
import com.openvuture.palvera.launcher.UploadedFont
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Data, not a callback: only a value survives the picker returning to a recreated activity. */
enum class FontTarget {
    Headings,
    Text,
    ;

    fun applyTo(settings: Settings, font: FontChoice): Settings = when (this) {
        Headings -> settings.copy(appearance = settings.appearance.copy(headingFont = font))
        Text -> settings.copy(appearance = settings.appearance.copy(bodyFont = font))
    }
}

class FontController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val updateSettings: ((Settings) -> Settings) -> Unit,
    /** Sends every setting that used a deleted font back to its default; false when the write was lost. */
    private val forgetFont: suspend (String) -> Boolean,
    private val report: (String) -> Unit,
) {
    private val library = FontLibrary(context.filesDir, context.contentResolver)

    /** One file op at a time: start-up cleanup would delete a font that is still being imported. */
    private val files = Mutex()

    private val _fonts = MutableStateFlow<List<UploadedFont>>(emptyList())
    val fonts: StateFlow<List<UploadedFont>> = _fonts.asStateFlow()

    init {
        // Merged, not assigned: an import can finish before this first read does.
        scope.launch {
            files.withLock {
                val loaded = withContext(Dispatchers.IO) { library.loadAll() }
                _fonts.update { current -> merged(current, loaded) }
            }
        }
    }

    fun import(uri: Uri, target: FontTarget?, onImported: (FontChoice) -> Unit = {}) {
        scope.launch {
            val font = try {
                files.withLock {
                    withContext(Dispatchers.IO) { library.import(uri) }
                        .also { font -> _fonts.update { current -> merged(current, listOf(font)) } }
                }
            } catch (e: FontImportException) {
                report(context.getString(e.reason, *e.reasonArgs))
                return@launch
            }
            val choice = FontChoice.Uploaded(font.id)
            target?.let { updateSettings { settings -> it.applyTo(settings, choice) } }
            onImported(choice)
        }
    }

    /** Runs [block] while no font is being imported or deleted; a settings import swaps the files in it. */
    suspend fun <T> whileLibraryLocked(block: suspend () -> T): T = files.withLock { block() }

    /** Deletes the font and clears settings naming it, under the lock so an import cannot revive it. */
    fun delete(id: String) {
        scope.launch {
            val deleted = files.withLock {
                val gone = withContext(Dispatchers.IO) { library.delete(id) }
                if (gone) {
                    _fonts.update { current -> current.filterNot { it.id == id } }
                    // The file is gone either way; a lost write only leaves the slot drawing the system face.
                    if (!forgetFont(id)) Log.w(TAG, "font $id deleted, but the settings still name it")
                }
                gone
            }
            if (!deleted) report(context.getString(R.string.settings_font_not_deleted))
        }
    }

    private fun merged(first: List<UploadedFont>, second: List<UploadedFont>): List<UploadedFont> =
        (first + second).distinctBy { it.id }.sortedBy { it.name.lowercase() }

    private companion object {
        const val TAG = "PalveraFonts"
    }
}
