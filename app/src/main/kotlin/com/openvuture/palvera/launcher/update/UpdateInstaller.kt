package com.openvuture.palvera.launcher.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** What the update card needs from the downloader; the tests stand in for it. */
interface UpdatePackage {
    /** The verified APK, or null without a published SHA-256, when it could not be fetched, or when it did not match. */
    suspend fun download(release: Release, onProgress: (percent: Int) -> Unit): File?

    /** Hands the APK to Android's installer, which asks the user before anything is replaced. */
    suspend fun install(apk: File): Boolean

    /** Removes downloaded APKs; they are 30 MB each and useless once installed. */
    fun clear()
}

/** For a build whose store brings the updates: nothing to fetch, nothing to install. */
object NoUpdatePackage : UpdatePackage {
    override suspend fun download(release: Release, onProgress: (Int) -> Unit): File? = null
    override suspend fun install(apk: File): Boolean = false
    override fun clear() = Unit
}

/** Fetches the release APK into the cache and installs it through a [PackageInstaller] session. */
class UpdateInstaller(context: Context) : UpdatePackage {

    private val appContext = context.applicationContext
    private val folder = File(appContext.cacheDir, FOLDER)
    private var openSessionId = -1

    override suspend fun download(release: Release, onProgress: (Int) -> Unit): File? = withContext(Dispatchers.IO) {
        val url = release.apkUrl ?: return@withContext null
        val expected = release.sha256 ?: return@withContext null
        clear()
        folder.mkdirs()
        val part = File(folder, "palvera-${release.version}.apk.part")
        var connection: HttpURLConnection? = null
        try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "download: $url answered ${connection.responseCode}")
                return@withContext null
            }
            val total = connection.contentLengthLong
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var shown = -1
            connection.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        done += read
                        val percent = if (total > 0) (done * 100 / total).toInt() else 0
                        if (percent != shown) {
                            shown = percent
                            onProgress(percent)
                        }
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != expected) {
                Log.w(TAG, "download: SHA-256 $actual does not match $expected")
                part.delete()
                return@withContext null
            }
            File(folder, "palvera-${release.version}.apk").takeIf { part.renameTo(it) }
        } catch (e: CancellationException) {
            part.delete()
            throw e
        } catch (e: Exception) {
            // Offline, a broken connection or a full disk: the card offers to try again.
            Log.w(TAG, "download: $url failed", e)
            part.delete()
            null
        } finally {
            connection?.disconnect()
        }
    }

    override suspend fun install(apk: File): Boolean = withContext(Dispatchers.IO) {
        val installer = appContext.packageManager.packageInstaller
        // A second tap or a dialog left unanswered: only the newest session may ask the user.
        if (openSessionId >= 0) runCatching { installer.abandonSession(openSessionId) }
        var sessionId = -1
        try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setSize(apk.length())
            // Any other app in the APK fails the session instead of being installed beside Palvera.
            params.setAppPackageName(appContext.packageName)
            sessionId = installer.createSession(params)
            openSessionId = sessionId
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite(apk.name, 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                // Mutable: the installer adds the status and its confirmation screen to this intent.
                val callback = PendingIntent.getBroadcast(
                    appContext,
                    0,
                    Intent(appContext, UpdateInstallReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(callback.intentSender)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "install: session for ${apk.name} failed", e)
            if (sessionId >= 0) runCatching { installer.abandonSession(sessionId) }
            false
        }
    }

    override fun clear() {
        folder.listFiles()?.forEach { it.delete() }
    }

    private companion object {
        const val TAG = "PalveraUpdate"
        const val FOLDER = "updates"
        const val USER_AGENT = "Palvera"
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 30_000
        const val BUFFER_BYTES = 64 * 1024
    }
}
