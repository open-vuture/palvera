package com.openvuture.palvera.launcher

import android.content.ContentResolver
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.annotation.StringRes
import com.openvuture.palvera.R
import com.openvuture.palvera.data.LEGACY_FONT_ID
import com.openvuture.palvera.data.isValidFontId
import java.io.File
import java.io.IOException
import java.util.UUID

class UploadedFont(val id: String, val name: String, val typeface: Typeface)

class FontImportException(@StringRes val reason: Int, vararg val reasonArgs: Any) :
    Exception("font not taken (reason $reason)")

/** Uploaded fonts copied into the app (URI grants die with the process); blocking I/O. */
class FontLibrary(filesDir: File, private val resolver: ContentResolver) {
    private val root = File(filesDir, "fonts")

    /** A directory without a loadable font (killed import, only .part) is deleted. */
    fun loadAll(): List<UploadedFont> {
        adoptLegacyFont()
        val directories = root.listFiles { file -> file.isDirectory && isValidFontId(file.name) }.orEmpty()

        return directories.mapNotNull { directory ->
            val file = directory.listFiles { file -> file.extension.lowercase() in EXTENSIONS }?.firstOrNull()
            val typeface = file?.let(::typefaceOf)
            if (file == null || typeface == null) {
                Log.w(TAG, "removing ${directory.path}: no loadable font in it")
                directory.deleteRecursively()
                null
            } else {
                // Older builds kept a link to `/Palvera/Fonts` here; that folder is no longer used.
                File(directory, LEGACY_LINK_FILE).delete()
                UploadedFont(directory.name, file.nameWithoutExtension, typeface)
            }
        }.sortedBy { it.name.lowercase() }
    }

    /** Read-only, so a second window never tidies up behind a running import. */
    fun find(id: String): UploadedFont? {
        val file = fontFileOf(id) ?: return null
        return typefaceOf(file)?.let { UploadedFont(id, file.nameWithoutExtension, it) }
    }

    /** Written as .part and renamed after validation; type comes from the file signature. */
    fun import(uri: Uri): UploadedFont {
        val directory = File(root, UUID.randomUUID().toString())

        try {
            val displayName = displayNameOf(uri)
            val name = displayName.substringBeforeLast('.').let(::safeFileName).ifEmpty { "Font" }
            directory.mkdirs()
            val partial = File(directory, "$name.part")
            copy(uri, partial)

            val extension = fontExtensionOf(partial) ?: throw FontImportException(R.string.settings_font_not_a_font)
            val file = File(directory, "$name.$extension")
            if (!partial.renameTo(file)) throw IOException("cannot move ${partial.name} to ${file.name}")

            val typeface = typefaceOf(file) ?: throw FontImportException(R.string.settings_font_not_loaded)
            return UploadedFont(directory.name, name, typeface)
        } catch (e: FontImportException) {
            directory.deleteRecursively()
            throw e
        } catch (e: IOException) {
            directory.deleteRecursively()
            Log.w(TAG, "cannot import font from $uri", e)
            throw FontImportException(R.string.settings_font_not_read)
        } catch (e: RuntimeException) {
            // Revoked grants and refusing providers end up here.
            directory.deleteRecursively()
            Log.w(TAG, "provider refused font $uri", e)
            throw FontImportException(R.string.settings_font_not_read)
        }
    }

    fun delete(id: String): Boolean {
        if (!isValidFontId(id)) return false
        val deleted = File(root, id).deleteRecursively()
        if (!deleted) Log.w(TAG, "could not delete font $id in ${root.path}")
        return deleted
    }

    private fun fontFileOf(id: String): File? =
        if (isValidFontId(id)) File(root, id).listFiles { file -> file.extension.lowercase() in EXTENSIONS }?.firstOrNull() else null

    /** Moves the pre-library fonts/own-font file into the library under LEGACY_FONT_ID. */
    private fun adoptLegacyFont() {
        File(root, "own-font.tmp").delete()
        val legacy = File(root, "own-font")
        if (!legacy.isFile) return

        // Old imports accepted collections (ttcf); `ttf` only names the file.
        val extension = fontExtensionOf(legacy) ?: typefaceOf(legacy)?.let { "ttf" }
        if (extension == null) {
            Log.w(TAG, "dropping ${legacy.path}: not a font")
            legacy.delete()
            return
        }
        val directory = File(root, LEGACY_FONT_ID).apply { mkdirs() }
        if (!legacy.renameTo(File(directory, "Own font.$extension"))) Log.w(TAG, "cannot adopt ${legacy.path}")
    }

    private fun displayNameOf(uri: Uri): String =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()

    private fun copy(uri: Uri, target: File) {
        val input = resolver.openInputStream(uri) ?: throw IOException("cannot open $uri")
        input.use { stream ->
            target.outputStream().use { out ->
                val buffer = ByteArray(BUFFER_BYTES)
                var total = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BYTES) {
                        throw FontImportException(R.string.settings_font_too_large, MAX_BYTES / MEGABYTE)
                    }
                    out.write(buffer, 0, read)
                }
            }
        }
    }

    /** `otf` for OpenType with CFF outlines (`OTTO`), `ttf` for TrueType (`00 01 00 00` or `true`), else null. */
    private fun fontExtensionOf(file: File): String? {
        val head = ByteArray(SIGNATURE_BYTES)
        val read = file.inputStream().use { it.read(head) }
        if (read < SIGNATURE_BYTES) return null
        return when {
            head.contentEquals(OPENTYPE_CFF) -> "otf"
            TRUETYPE.any { it.contentEquals(head) } -> "ttf"
            else -> null
        }
    }

    /** `Typeface.Builder` answers null for a file it cannot use, where `createFromFile` quietly hands back the default. */
    private fun typefaceOf(file: File): Typeface? = try {
        Typeface.Builder(file).build()
    } catch (e: RuntimeException) {
        Log.w(TAG, "font ${file.path} failed to build", e)
        null
    }

    private companion object {
        const val TAG = "FontLibrary"
        val EXTENSIONS = setOf("ttf", "otf")
        const val MEGABYTE = 1024 * 1024

        /** Large CJK families run to about 20 MB; nothing past that is a font worth a launcher. */
        const val MAX_BYTES = 24L * MEGABYTE
        const val BUFFER_BYTES = 64 * 1024
        const val SIGNATURE_BYTES = 4
        const val LEGACY_LINK_FILE = "source"
        val OPENTYPE_CFF = "OTTO".toByteArray(Charsets.US_ASCII)
        val TRUETYPE = listOf(byteArrayOf(0x00, 0x01, 0x00, 0x00), "true".toByteArray(Charsets.US_ASCII))
    }
}

/** Keeps a picked file's name readable while making sure it stays one plain file name. */
internal fun safeFileName(name: String): String =
    name.filter { it.isLetterOrDigit() || it in " -_()" }.trim().take(MAX_NAME_LENGTH)

private const val MAX_NAME_LENGTH = 60
