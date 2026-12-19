package com.joebuildsthings.frost.update

import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** Reads published releases from the GitHub Releases API. The only network call Frost makes. */
object ReleaseFeed {

    private const val TIMEOUT_MS = 10_000
    private const val MAX_BODY_BYTES = 512 * 1024

    /** Blocking. Call off the main thread. Sends no identifiers, only standard HTTP headers. */
    fun fetch(repo: String): String {
        val conn = URL("https://api.github.com/repos/$repo/releases?per_page=20").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "Frost-Music-Player-Updater")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Release feed returned HTTP ${conn.responseCode}")
            }
            return conn.inputStream.use { readBoundedUtf8(it, MAX_BODY_BYTES) }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Keeps published, non pre-release releases with a valid version and an APK asset. The APK
     * link must point at this repository's own release downloads, so a tampered feed cannot
     * send users to some other site. Android itself refuses an update signed with another key.
     */
    fun parse(json: String, repo: String): List<Release> {
        val out = ArrayList<Release>()
        val arr = try {
            JSONArray(json)
        } catch (e: Exception) {
            return out
        }
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            if (r.optBoolean("draft") || r.optBoolean("prerelease")) continue
            val tag = r.optString("tag_name")
            val version = AppVersion.parse(tag) ?: continue
            val assets = r.optJSONArray("assets") ?: continue
            var apk: String? = null
            for (j in 0 until assets.length()) {
                val a = assets.optJSONObject(j) ?: continue
                val url = a.optString("browser_download_url")
                if (a.optString("name").endsWith(".apk", ignoreCase = true) && isTrustedDownload(url, repo)) {
                    apk = url
                    break
                }
            }
            out.add(
                Release(
                    tag = tag,
                    version = version,
                    apkUrl = apk ?: continue,
                    pageUrl = r.optString("html_url").takeIf { isTrustedPage(it, repo) }
                        ?: "https://github.com/$repo/releases",
                    notes = r.optString("body").trim()
                )
            )
        }
        return out
    }

    internal fun isTrustedDownload(url: String, repo: String): Boolean {
        if (!isValidRepo(repo)) return false
        val uri = parseTrustedUri(url) ?: return false
        val prefix = "/$repo/releases/download/"
        val path = uri.rawPath ?: return false
        return path.startsWith(prefix) && path.length > prefix.length
    }

    internal fun isTrustedPage(url: String, repo: String): Boolean {
        if (!isValidRepo(repo)) return false
        val uri = parseTrustedUri(url) ?: return false
        val path = uri.rawPath ?: return false
        val base = "/$repo/releases"
        return path == base || (path.startsWith("$base/") && path.length > base.length + 1)
    }

    private fun isValidRepo(repo: String): Boolean {
        val parts = repo.split('/')
        return parts.size == 2 && parts.all { it.isNotEmpty() && it != "." && it != ".." && !it.contains('\\') }
    }

    private fun parseTrustedUri(url: String): URI? {
        if (url.isBlank() || url.contains('\\')) return null
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return null
        }
        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        if (!"github.com".equals(uri.host, ignoreCase = true)) return null
        if (uri.rawUserInfo != null || uri.port != -1) return null
        if (uri.rawQuery != null || uri.rawFragment != null) return null
        val rawPath = uri.rawPath ?: return null
        if (rawPath.contains("%2e", ignoreCase = true) ||
            rawPath.contains("%2f", ignoreCase = true) ||
            rawPath.contains("%5c", ignoreCase = true)
        ) {
            return null
        }
        val normalized = uri.normalize().rawPath ?: return null
        if (normalized != rawPath || normalized.contains("..")) return null
        return uri
    }

    internal fun readBoundedUtf8(stream: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val n = stream.read(buf, 0, minOf(buf.size, maxBytes - total + 1))
            if (n < 0) break
            total += n
            if (total > maxBytes) {
                throw IOException("Release feed exceeded $maxBytes bytes")
            }
            out.write(buf, 0, n)
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }
}
