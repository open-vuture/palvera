package com.openvuture.palvera.launcher.update

import android.util.Log
import com.openvuture.palvera.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** A public release as far as the update needs it; [apkUrl] and [sha256] are null when the release has no APK. */
data class Release(val version: String, val apkUrl: String?, val sha256: String?)

/** One file attached to a release, as GitHub lists it. */
data class ReleaseAsset(val name: String, val url: String, val digest: String?)

/** Asks GitHub for the newest public release; `releases/latest` leaves out drafts and pre-releases. */
object ReleaseCheck {

    private const val TAG = "PalveraUpdate"
    private const val LATEST_URL = BuildConfig.UPDATE_RELEASES_URL
    private const val TIMEOUT_MS = 10_000
    private const val USER_AGENT = "Palvera"

    /** The newest release, its version without the leading "v", or null when GitHub could not be asked. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = URL(LATEST_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            // Android's default agent names the phone model and build; GitHub only needs some agent.
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "release check: $LATEST_URL answered ${connection.responseCode}")
                return@withContext null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val version = json.getString("tag_name").removePrefix("v")
            val assets = assets(json.optJSONArray("assets"))
            val apk = pickApk(version, assets)
            val sha256 = apk?.digest?.let(::sha256Of) ?: apk?.let { sidecarSha256(it, assets) }
            Release(version, apk?.url, sha256)
        } catch (e: CancellationException) {
            throw e
        } catch (e: JSONException) {
            Log.w(TAG, "release check: unexpected answer from $LATEST_URL", e)
            null
        } catch (e: Exception) {
            // Offline, refused, or anything else: a failed check must never take the launcher down.
            Log.w(TAG, "release check: $LATEST_URL not reachable", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** The release's own APK by its published name, else the only APK attached. */
    fun pickApk(version: String, assets: List<ReleaseAsset>): ReleaseAsset? {
        val apks = assets.filter { it.name.endsWith(".apk") && it.url.startsWith("https://") }
        return apks.firstOrNull { it.name == "palvera-$version.apk" } ?: apks.singleOrNull()
    }

    /** A release server without digests carries "<apk>.sha256" beside the APK instead. */
    private fun sidecarSha256(apk: ReleaseAsset, assets: List<ReleaseAsset>): String? {
        val sidecar = assets.firstOrNull { it.name == "${apk.name}.sha256" && it.url.startsWith("https://") } ?: return null
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(sidecar.url).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "release check: ${sidecar.url} answered ${connection.responseCode}")
                return null
            }
            sha256Line(connection.inputStream.bufferedReader().use { it.readText() })
                ?: null.also { Log.w(TAG, "release check: no SHA-256 in ${sidecar.url}") }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Without the hash Download falls back to the download page; the check itself stands.
            Log.w(TAG, "release check: ${sidecar.url} not readable", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** The hash from a `sha256sum` line ("<hex>  <file>"), or null when the text holds none. */
    fun sha256Line(text: String): String? =
        text.trim().substringBefore(' ').lowercase().takeIf { hash -> hash.length == 64 && hash.all { it in "0123456789abcdef" } }

    /** GitHub writes digests as "sha256:<hex>"; any other kind is not checked against. */
    fun sha256Of(digest: String): String? =
        digest.removePrefix("sha256:").takeIf { digest.startsWith("sha256:") && it.length == 64 }?.lowercase()

    private fun assets(array: JSONArray?): List<ReleaseAsset> = (0 until (array?.length() ?: 0)).mapNotNull { index ->
        val asset = array!!.optJSONObject(index) ?: return@mapNotNull null
        ReleaseAsset(
            name = asset.optString("name"),
            url = asset.optString("browser_download_url"),
            digest = asset.optString("digest").takeIf { it.isNotEmpty() && it != "null" },
        )
    }

    /** Compares numbers part by part; a suffix such as "-debug" is ignored. Unreadable versions are never newer. */
    fun isNewer(candidate: String, installed: String): Boolean {
        val new = parts(candidate) ?: return false
        val current = parts(installed) ?: return false
        for (index in 0 until maxOf(new.size, current.size)) {
            val difference = new.getOrElse(index) { 0 } - current.getOrElse(index) { 0 }
            if (difference != 0) return difference > 0
        }
        return false
    }

    private fun parts(version: String): List<Int>? =
        version.substringBefore('-').split('.').map { it.toIntOrNull() ?: return null }
}
