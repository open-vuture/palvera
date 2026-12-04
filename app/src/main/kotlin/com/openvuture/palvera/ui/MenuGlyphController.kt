package com.openvuture.palvera.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.vector.ImageVector
import com.openvuture.palvera.R
import com.openvuture.palvera.data.MenuGlyph
import com.openvuture.palvera.data.PalveraStore
import com.openvuture.palvera.launcher.svg.LucideCatalog
import com.openvuture.palvera.launcher.svg.LucideIcon
import com.openvuture.palvera.launcher.svg.SvgGlyph
import com.openvuture.palvera.launcher.svg.SvgParseException
import com.openvuture.palvera.launcher.svg.parseSvgGlyph
import com.openvuture.palvera.ui.menu.toImageVectorOrNull
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The imported corner glyph SVG, copied in because picker grants die with the process. */
class MenuGlyphController(
    private val context: Context,
    private val store: PalveraStore,
    private val scope: CoroutineScope,
    private val report: (String) -> Unit,
) {
    private val resolver = context.contentResolver
    private val file = File(context.filesDir, "menu/glyph.svg")

    private val _glyph = MutableStateFlow<SvgGlyph?>(null)

    val glyph: StateFlow<SvgGlyph?> = _glyph.asStateFlow()

    private val lucide = LucideCatalog(context.assets)
    private val _lucideVector = MutableStateFlow<ImageVector?>(null)

    val lucideVector: StateFlow<ImageVector?> = _lucideVector.asStateFlow()

    /** Lucide icons matching [query], best first. */
    suspend fun searchLucide(query: String): List<LucideIcon> =
        withContext(Dispatchers.Default) { LucideCatalog.search(lucide.all(), query) }

    suspend fun lucideVectorOf(icon: LucideIcon): ImageVector? = withContext(Dispatchers.Default) {
        try {
            parseSvgGlyph(icon.toSvg()).toImageVectorOrNull()
        } catch (e: SvgParseException) {
            Log.w(TAG, "lucide icon ${icon.name} does not parse", e)
            null
        }
    }

    init {
        scope.launch {
            store.settings.map { it.menu.glyphLucide }.distinctUntilChanged().collect { name ->
                _lucideVector.value = name?.let { lucide.named(it) }?.let { lucideVectorOf(it) }
            }
        }
    }

    init {
        scope.launch {
            val stored = withContext(Dispatchers.IO) {
                if (!file.exists()) return@withContext null
                try {
                    parseSvgGlyph(file.readText()).also(::requireDrawable)
                } catch (e: SvgParseException) {
                    // An older build's file this one cannot draw falls back instead of failing every start.
                    Log.w(TAG, "stored menu glyph is unusable, falling back to the default", e)
                    file.delete()
                    null
                }
            }
            _glyph.value = stored
            if (stored == null) {
                store.updateSettings { settings ->
                    if (settings.menu.glyph == MenuGlyph.Svg) settings.copy(menu = settings.menu.copy(glyph = MenuGlyph.Lucide)) else settings
                }
            }
        }
    }

    fun import(uri: Uri) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { readAndStore(uri) }
            result.onSuccess { glyph ->
                _glyph.value = glyph
                store.updateSettings { it.copy(menu = it.menu.copy(glyph = MenuGlyph.Svg)) }
            }.onFailure { failure ->
                val reason = failure as? SvgParseException
                report(
                    if (reason != null) context.getString(reason.reason, *reason.reasonArgs)
                    else context.getString(R.string.menu_glyph_unusable),
                )
            }
        }
    }

    private fun readAndStore(uri: Uri): Result<SvgGlyph> = try {
        val text = resolver.openInputStream(uri)?.use { stream ->
            val bytes = stream.readNBytesCompat(MAX_BYTES + 1)
            if (bytes.size > MAX_BYTES) throw SvgParseException(R.string.menu_svg_too_large, MAX_BYTES / 1024)
            bytes.toString(Charsets.UTF_8)
        } ?: throw SvgParseException(R.string.menu_svg_not_opened)
        val glyph = parseSvgGlyph(text)
        requireDrawable(glyph)
        file.parentFile?.mkdirs()
        file.writeText(text)
        Result.success(glyph)
    } catch (e: SvgParseException) {
        Result.failure(e)
    } catch (e: IOException) {
        Log.w(TAG, "cannot read glyph from $uri", e)
        Result.failure(SvgParseException(R.string.menu_svg_not_read))
    } catch (e: SecurityException) {
        Log.w(TAG, "no permission to read $uri", e)
        Result.failure(SvgParseException(R.string.menu_svg_not_read))
    }

    /** Throws when a path's data is one Compose cannot draw; checked before anything is stored. */
    private fun requireDrawable(glyph: SvgGlyph) {
        if (glyph.toImageVectorOrNull() == null) {
            throw SvgParseException(R.string.menu_svg_undrawable_path)
        }
    }

    private companion object {
        const val TAG = "MenuGlyph"

        /** An icon is a few kilobytes; anything far beyond that is not a glyph. */
        const val MAX_BYTES = 256 * 1024
    }
}

/** `InputStream.readNBytes` needs API 33; this reads at most [limit] bytes on any version. */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
