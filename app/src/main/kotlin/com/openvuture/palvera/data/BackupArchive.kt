package com.openvuture.palvera.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class BackupFormat {
    /** Format version 2 and later: a ZIP with the settings JSON and the library files. */
    Archive,

    /** Format version 1: the settings JSON alone. */
    PlainJson,
    Unknown,
}

/** One entry of a backup archive, after its name was checked. */
sealed interface BackupEntry {
    data object Settings : BackupEntry

    data class LibraryFile(val directory: String, val relativePath: String) : BackupEntry
}

/** A sound archive whose library names pictures it does not carry; importing it would lose them. */
class BackupIncompleteException(val missingIds: List<String>) :
    IllegalArgumentException("${missingIds.size} wallpaper file(s) named in the settings are not in the archive: ${missingIds.take(5)}")

class NotEnoughStorageException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Backup ZIP (format 2+): `settings.json` first, then library dirs as `files/<directory>/...`. */
object BackupArchive {

    const val SETTINGS_ENTRY = "settings.json"
    private const val FILES_PREFIX = "files"

    /** Wallpapers with their names, uploaded fonts, depth answers and the own menu glyph. */
    val CARRIED_DIRECTORIES = listOf("wallpapers", "fonts", "depth", "menu")

    /** Generous for a library of videos, and still a stop for a file that never ends. */
    const val MAX_TOTAL_BYTES = 8L * 1024 * 1024 * 1024
    const val MAX_SETTINGS_BYTES = 1_000_000
    private const val MAX_ENTRIES = 100_000
    private const val MAX_NAME_LENGTH = 512

    /** Below a library directory: `fonts/<id>/<file>` is the deepest the app keeps anything. */
    private const val MAX_DEPTH_BELOW_DIRECTORY = 2

    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    const val HEAD_BYTES = 64

    fun detectFormat(head: ByteArray): BackupFormat {
        if (head.size >= ZIP_MAGIC.size && head.copyOf(ZIP_MAGIC.size).contentEquals(ZIP_MAGIC)) return BackupFormat.Archive
        val start = if (head.size >= UTF8_BOM.size && head.copyOf(UTF8_BOM.size).contentEquals(UTF8_BOM)) UTF8_BOM.size else 0
        val first = head.drop(start).map { it.toInt().toChar() }.firstOrNull { !it.isWhitespace() }
        return if (first == '{') BackupFormat.PlainJson else BackupFormat.Unknown
    }

    /** Plain JSON is version 1 only; an archive must be at least the version that introduced it. */
    fun requireVersionFits(format: BackupFormat, formatVersion: Int) {
        when (format) {
            BackupFormat.Archive -> require(formatVersion >= SettingsBackup.FIRST_VERSION_WITH_FILES) {
                "an archive with format version $formatVersion"
            }
            BackupFormat.PlainJson -> require(formatVersion < SettingsBackup.FIRST_VERSION_WITH_FILES) {
                "a plain settings file with format version $formatVersion, which needs its files"
            }
            BackupFormat.Unknown -> throw IllegalArgumentException("not a Palvera backup")
        }
    }

    /** Rejects absolute, `..`, backslash or control-char names and dirs outside the libraries. */
    fun requireSafeEntry(name: String): BackupEntry {
        require(name.isNotEmpty() && name.length <= MAX_NAME_LENGTH) { "entry name of length ${name.length}" }
        require(name.none { it == '\\' || it.isISOControl() }) { "entry '$name' has a backslash or control character" }
        if (name == SETTINGS_ENTRY) return BackupEntry.Settings
        val segments = name.split('/')
        require(segments.none { it.isEmpty() || it == "." || it == ".." }) { "entry '$name' is not a plain relative path" }
        require(segments.size in 3..(2 + MAX_DEPTH_BELOW_DIRECTORY) && segments[0] == FILES_PREFIX) {
            "entry '$name' is outside $FILES_PREFIX/<directory>/"
        }
        require(segments[1] in CARRIED_DIRECTORIES) { "entry '$name' names an unknown directory '${segments[1]}'" }
        return BackupEntry.LibraryFile(segments[1], segments.drop(2).joinToString("/"))
    }

    /** Skips half-written copies (`.part`, `.tmp`) and old folder links. */
    fun isCarried(relativePath: String): Boolean {
        val name = relativePath.substringAfterLast('/')
        return !name.startsWith('.') && PARTIAL_SUFFIXES.none(name::endsWith) && !name.endsWith(".source") && name != "source"
    }

    /** Throws [IOException] above [MAX_TOTAL_BYTES], so no backup is written that cannot import. */
    fun write(output: OutputStream, settingsJson: String, filesDir: File) {
        val carried = CARRIED_DIRECTORIES.flatMap { directory -> carriedFiles(File(filesDir, directory)).map { directory to it } }
        val totalBytes = carried.sumOf { (_, file) -> file.length() }
        if (totalBytes > MAX_TOTAL_BYTES) throw IOException("library of $totalBytes bytes exceeds the backup limit of $MAX_TOTAL_BYTES")

        ZipOutputStream(output.buffered()).use { zip ->
            zip.setLevel(Deflater.DEFAULT_COMPRESSION)
            zip.putNextEntry(ZipEntry(SETTINGS_ENTRY))
            zip.write(settingsJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for ((directory, file) in carried) {
                val relative = file.relativeTo(File(filesDir, directory)).invariantSeparatorsPath
                // Pictures and videos are compressed already; deflating them again only costs time.
                zip.setLevel(if (file.extension.lowercase() in PACKED) Deflater.NO_COMPRESSION else Deflater.DEFAULT_COMPRESSION)
                zip.putNextEntry(ZipEntry("$FILES_PREFIX/$directory/$relative"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private fun carriedFiles(root: File): List<File> =
        root.walkTopDown().maxDepth(MAX_DEPTH_BELOW_DIRECTORY)
            .filter { it.isFile && isCarried(it.relativeTo(root).invariantSeparatorsPath) }
            .toList()

    /** Unpacks into [staging] and returns the settings JSON; the caller cleans up [staging]. */
    fun extract(input: InputStream, staging: File): String {
        val stagingRoot = staging.canonicalFile
        var settings: String? = null
        var totalBytes = 0L
        var entryCount = 0
        val seen = HashSet<String>()

        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntryChecked() ?: break
                entryCount++
                require(entryCount <= MAX_ENTRIES) { "more than $MAX_ENTRIES entries" }
                // Directory entries carry nothing; the files below them create what they need.
                if (entry.isDirectory) continue
                require(seen.add(entry.name)) { "entry '${entry.name}' appears twice" }
                val budget = MAX_TOTAL_BYTES - totalBytes
                when (val checked = requireSafeEntry(entry.name)) {
                    BackupEntry.Settings -> {
                        val bytes = zip.readLimited(MAX_SETTINGS_BYTES.toLong(), entry.name)
                        totalBytes += bytes.size
                        settings = bytes.toString(Charsets.UTF_8)
                    }
                    is BackupEntry.LibraryFile -> {
                        val target = File(File(stagingRoot, checked.directory), checked.relativePath).canonicalFile
                        require(target.path.startsWith(stagingRoot.path + File.separator)) { "entry '${entry.name}' leaves the staging directory" }
                        target.parentFile?.let { if (!it.isDirectory && !it.mkdirs()) throw IOException("cannot create ${it.path}") }
                        totalBytes += target.outputStream().use { out -> zip.copyLimited(out, budget, entry.name) }
                    }
                }
            }
        }
        return requireNotNull(settings) { "no $SETTINGS_ENTRY in the archive" }
    }

    /** Refuses wallpaper entries whose picture is missing: the import would show nothing. */
    fun requireLibraryComplete(values: Map<String, Any>, staging: File) {
        val entries = values[WALLPAPER_ENTRIES_KEY] as? Set<*> ?: return
        val wallpapers = File(staging, WALLPAPERS_DIRECTORY)
        val missing = entries.filterIsInstance<String>()
            .mapNotNull { WallpaperEntry.decodePositioned(it)?.second }
            .filterNot { entry -> hasFiles(entry, wallpapers) }
            .map { it.id }
        if (missing.isNotEmpty()) throw BackupIncompleteException(missing)
    }

    /** Drops entries without a file, or the backup would refuse to import. */
    fun withoutDanglingEntries(settingsJson: String, filesDir: File): String {
        val root = JSONObject(settingsJson)
        val entries = root.optJSONObject("values")?.optJSONObject(WALLPAPER_ENTRIES_KEY) ?: return settingsJson
        val stored = entries.getJSONArray("value")
        val wallpapers = File(filesDir, WALLPAPERS_DIRECTORY)
        val kept = (0 until stored.length()).map(stored::getString).filter { encoded ->
            val entry = WallpaperEntry.decodePositioned(encoded)?.second
            entry == null || hasFiles(entry, wallpapers)
        }
        if (kept.size == stored.length()) return settingsJson
        entries.put("value", JSONArray(kept))
        return root.toString(2)
    }

    /** The still every entry shows, and for a video the video itself. */
    private fun hasFiles(entry: WallpaperEntry, wallpapers: File): Boolean {
        // An id is a bare file name; one that climbs out could point at this phone's own library.
        if (entry.id.any { it == '/' || it == '\\' } || entry.id.startsWith('.')) return false
        if (!File(wallpapers, entry.id + WallpaperEntry.STILL_EXTENSION).isFile) return false
        return !entry.isVideo || WallpaperEntry.VIDEO_EXTENSIONS.any { File(wallpapers, "${entry.id}.$it").isFile }
    }

    /** Unpacked copy (about the archive size) plus as much again for the settings write and headroom. */
    fun requiredFreeBytes(archiveBytes: Long): Long = archiveBytes * 2

    /** API 34+ throws [ZipException] for `..` or absolute names: report as unsound, not a read failure. */
    private fun ZipInputStream.nextEntryChecked(): ZipEntry? = try {
        nextEntry
    } catch (e: ZipException) {
        throw IllegalArgumentException("unsound archive entry: ${e.message}", e)
    }

    private fun InputStream.readLimited(limit: Long, entryName: String): ByteArray {
        val out = ByteArrayOutputStream()
        copyLimited(out, limit, entryName)
        return out.toByteArray()
    }

    private fun InputStream.copyLimited(out: OutputStream, limit: Long, entryName: String): Long {
        val buffer = ByteArray(BUFFER_BYTES)
        var copied = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) return copied
            copied += read
            require(copied <= limit) { "entry '$entryName' goes past the $limit bytes left for it" }
            out.write(buffer, 0, read)
        }
    }

    private const val BUFFER_BYTES = 64 * 1024
    private const val WALLPAPER_ENTRIES_KEY = "wallpaper_entries"
    private const val WALLPAPERS_DIRECTORY = "wallpapers"
    private val PARTIAL_SUFFIXES = listOf(".part", ".tmp")
    private val PACKED = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "mp4", "webm")
}
