package com.openvuture.palvera.launcher

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import com.openvuture.palvera.data.WallpaperEntry
import com.openvuture.palvera.data.WallpaperOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Palvera's own wallpapers, each stored once per install so a deleted one does not come back. */
internal class DefaultWallpapers(private val context: Context, private val library: WallpaperLibrary) {

    private class Bundled(val asset: String, val orientation: WallpaperOrientation, val name: String)

    class Added(val asset: String, val entry: WallpaperEntry)

    /** One line per stored asset: asset, a tab, its library id. */
    private val ledger = File(context.filesDir, LEDGER)

    fun pending(): Boolean = BUNDLED.any { it.asset !in storedAssets() }

    suspend fun importMissing(): List<Added> = withContext(Dispatchers.IO) {
        val stored = storedAssets()
        BUNDLED.filter { it.asset !in stored }.mapNotNull { bundled ->
            val id = importAsset(bundled.asset, bundled.name) ?: return@mapNotNull null
            Added(bundled.asset, WallpaperEntry(id, orientation = bundled.orientation))
        }
    }

    fun markStored(added: List<Added>) {
        val lines = storedIds() + added.associate { it.asset to it.entry.id }
        // Written whole and renamed: a half-written line would make every asset count as missing.
        val draft = File(context.filesDir, "$LEDGER.tmp")
        try {
            draft.writeText(lines.entries.joinToString("") { (asset, id) -> "$asset\t$id\n" })
            if (!draft.renameTo(ledger)) throw IOException("cannot rename $draft to $ledger")
        } catch (e: IOException) {
            Log.w(TAG, "cannot write $ledger; ${added.map { it.asset }} may be added again", e)
        }
    }

    fun blossomIds(): List<String> = storedIds().let { ids -> BLOSSOMS.mapNotNull { ids[it] } }

    /** An update also has an incomplete ledger, but there the user's wallpaper is up and must stay. */
    fun isFreshInstall(): Boolean = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.firstInstallTime == info.lastUpdateTime
    } catch (e: PackageManager.NameNotFoundException) {
        Log.w(TAG, "cannot read this app's own install time", e)
        false
    }

    private fun storedAssets(): Set<String> = storedIds().keys

    private fun storedIds(): Map<String, String> = try {
        if (!ledger.exists()) {
            emptyMap()
        } else {
            ledger.readLines().mapNotNull { line ->
                val (asset, id) = line.split('\t').takeIf { it.size == 2 } ?: return@mapNotNull null
                asset to id
            }.toMap()
        }
    } catch (e: IOException) {
        Log.w(TAG, "cannot read $ledger", e)
        emptyMap()
    }

    private suspend fun importAsset(asset: String, name: String): String? {
        val copy = File(context.cacheDir, asset.substringAfterLast('/'))
        return try {
            context.assets.open(asset).use { input -> copy.outputStream().use { input.copyTo(it) } }
            library.import(Uri.fromFile(copy), name)
        } catch (e: IOException) {
            Log.w(TAG, "cannot read the bundled wallpaper $asset", e)
            null
        } finally {
            copy.delete()
        }
    }

    private companion object {
        const val TAG = "PalveraDefaults"
        const val LEDGER = "default-wallpapers"
        const val BLOSSOM_PORTRAIT = "wallpapers/blossom-portrait.jpg"
        const val BLOSSOM_LANDSCAPE = "wallpapers/blossom-landscape.jpg"
        val BLOSSOMS = listOf(BLOSSOM_PORTRAIT, BLOSSOM_LANDSCAPE)

        val BUNDLED = listOf(
            Bundled(BLOSSOM_PORTRAIT, WallpaperOrientation.Portrait, "Palvera blossom"),
            Bundled(BLOSSOM_LANDSCAPE, WallpaperOrientation.Landscape, "Palvera blossom, landscape"),
        )
    }
}
