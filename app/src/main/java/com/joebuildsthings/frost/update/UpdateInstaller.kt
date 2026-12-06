package com.joebuildsthings.frost.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.joebuildsthings.frost.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads a release APK into the app cache and hands it to Android's package installer.
 * Android only installs it over Frost when it is signed with the same key, so a bad file
 * can never replace the app; the SHA 256 check stops a corrupt or swapped download earlier.
 */
object UpdateInstaller {

    private const val TIMEOUT_MS = 20_000
    private const val MAX_BYTES = 100L * 1024 * 1024
    private const val DIR = "updates"

    /** In app install needs a content URI for the installer, which Android 7.0 and later accept. */
    val supported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N

    private fun authority(context: Context) = "${context.packageName}.updates"

    /** Blocking. Call off the main thread. Reports progress from 0 to 1, or -1 when the size is unknown. */
    fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File {
        if (!ReleaseFeed.isTrustedDownload(release.apkUrl, BuildConfig.UPDATE_REPO)) {
            throw IOException("Untrusted download link")
        }
        val dir = File(context.cacheDir, DIR).apply { mkdirs() }
        // Only the newest download is ever kept.
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "frost-${release.tag.filter { it.isLetterOrDigit() || it == '.' }}.apk")
        val partial = File(dir, target.name + ".part")

        val conn = URL(release.apkUrl).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Frost-Music-Player-Updater")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Download returned HTTP ${conn.responseCode}")
            }
            // contentLength, not contentLengthLong, which needs Android 7. An APK never nears 2 GB.
            val total = conn.contentLength.toLong().takeIf { it > 0 } ?: release.size
            if (total > MAX_BYTES) throw IOException("Update file is unexpectedly large")

            val digest = MessageDigest.getInstance("SHA-256")
            var read = 0L
            var lastReported = -1
            conn.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (Thread.currentThread().isInterrupted) throw IOException("Download cancelled")
                        val n = input.read(buf)
                        if (n < 0) break
                        read += n
                        if (read > MAX_BYTES) throw IOException("Update file is unexpectedly large")
                        digest.update(buf, 0, n)
                        output.write(buf, 0, n)
                        if (total > 0) {
                            val pct = (read * 100 / total).toInt()
                            if (pct != lastReported) {
                                lastReported = pct
                                onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                            }
                        } else if (lastReported != -2) {
                            lastReported = -2
                            onProgress(-1f)
                        }
                    }
                }
            }

            val expected = release.sha256
            if (expected != null) {
                val actual = digest.digest().joinToString("") { ((it.toInt() and 0xff) or 0x100).toString(16).substring(1) }
                if (actual != expected) throw IOException("Downloaded file failed its checksum")
            }
            if (!partial.renameTo(target)) throw IOException("Could not save the update")
            return target
        } catch (e: Exception) {
            partial.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }

    /** On Android 8.0 and later the user has to allow Frost to install apps once. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, authority(context), apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Removes a downloaded APK once it is no longer needed, for example after the update. */
    fun clear(context: Context) {
        File(context.cacheDir, DIR).listFiles()?.forEach { it.delete() }
    }
}
