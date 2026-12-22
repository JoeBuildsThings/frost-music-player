package com.joebuildsthings.frost.lyrics

import android.content.Context
import com.joebuildsthings.frost.BuildConfig
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.data.readTextAtomically
import com.joebuildsthings.frost.data.writeTextAtomically
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

sealed interface LyricsResult {
    data class Found(val lyrics: Lyrics) : LyricsResult
    data object Missing : LyricsResult
    data class Failed(val error: Exception) : LyricsResult
}

/**
 * Finds lyrics for a song. Order: earlier online finds, then lyrics that came with the music,
 * then LRCLIB (lrclib.net), a free and open lyrics database with timed lyrics. Only the title,
 * artist, album and length of the song playing are sent, and only when online lyrics are
 * switched on.
 */
class LyricsRepository(private val dir: File, private val fromFile: (Track) -> Lyrics?) {

    constructor(context: Context) : this(File(context.filesDir, "lyrics"), FileLyrics(context)::find)

    /**
     * Blocking, never touches the network. Null means only an online lookup can tell. A lookup
     * that found nothing still lets the file answer, and is not repeated for a few days.
     */
    fun local(track: Track, useCache: Boolean = true): LyricsResult? {
        val cached = if (useCache) cached(track) else null
        if (cached is LyricsResult.Found) return cached
        return fromFile(track)?.let { LyricsResult.Found(it) } ?: cached
    }

    /** Blocking. Returns null when nothing usable is cached. */
    fun cached(track: Track): LyricsResult? {
        val text = File(dir, "${track.id}.json").readTextAtomically() ?: return null
        return try {
            val o = JSONObject(text)
            if (o.optString("key") != cacheKey(track)) return null
            if (o.optBoolean("miss")) {
                val age = System.currentTimeMillis() - o.optLong("at")
                if (age in 0..MISS_TTL_MS) LyricsResult.Missing else null
            } else {
                LyricsResult.Found(decode(o))
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Blocking network lookup. Call off the main thread. */
    fun fetch(track: Track): LyricsResult {
        return try {
            val best = lookup(track)
            if (best == null) {
                store(track, JSONObject().put("miss", true))
                LyricsResult.Missing
            } else {
                val lyrics = decode(best)
                if (lyrics.isEmpty) {
                    store(track, JSONObject().put("miss", true))
                    LyricsResult.Missing
                } else {
                    store(
                        track,
                        JSONObject()
                            .put("synced", best.optString("syncedLyrics"))
                            .put("plain", best.optString("plainLyrics"))
                            .put("instrumental", best.optBoolean("instrumental"))
                    )
                    LyricsResult.Found(lyrics)
                }
            }
        } catch (e: Exception) {
            LyricsResult.Failed(e)
        }
    }

    fun forget(trackId: Long) {
        File(dir, "$trackId.json").delete()
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun store(track: Track, o: JSONObject) {
        o.put("key", cacheKey(track)).put("at", System.currentTimeMillis())
        try {
            File(dir, "${track.id}.json").writeTextAtomically(o.toString())
        } catch (e: Exception) {
            // A full disk only costs a repeat lookup later.
        }
    }

    private fun lookup(track: Track): JSONObject? {
        val title = LyricsQuery.title(track.title)
        val artist = LyricsQuery.leadArtist(track.artist)
        val seconds = (track.durationMs / 1000L).toInt()
        val unknownArtist = LyricsQuery.isUnknownArtist(track.artist)

        if (!unknownArtist && seconds in 1..3600) {
            for (name in listOf(track.artist.trim(), artist).distinct()) {
                val exact = request(
                    "/api/get",
                    listOf(
                        "track_name" to title,
                        "artist_name" to name,
                        "album_name" to track.album,
                        "duration" to seconds.toString()
                    )
                ) ?: continue
                val o = JSONObject(exact)
                if (hasLyrics(o)) return o
            }
        }

        val params = if (unknownArtist) {
            listOf("q" to title)
        } else {
            listOf("track_name" to title, "artist_name" to artist)
        }
        val found = request("/api/search", params) ?: return null
        val arr = JSONArray(found)
        return pickBest(arr, seconds)
    }

    /** Prefers timed lyrics, then the closest length. Rejects matches far off in length. */
    private fun pickBest(arr: JSONArray, seconds: Int): JSONObject? {
        var best: JSONObject? = null
        var bestScore = Int.MAX_VALUE
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (!hasLyrics(o)) continue
            val diff = if (seconds > 0) abs(o.optDouble("duration", 0.0).toInt() - seconds) else 0
            if (seconds > 0 && diff > MAX_LENGTH_DIFF_S) continue
            val score = diff + if (o.optString("syncedLyrics").isNullOrBlankJson()) 1000 else 0
            if (score < bestScore) {
                bestScore = score
                best = o
            }
        }
        return best
    }

    private fun hasLyrics(o: JSONObject): Boolean =
        o.optBoolean("instrumental") ||
            !o.optString("syncedLyrics").isNullOrBlankJson() ||
            !o.optString("plainLyrics").isNullOrBlankJson()

    private fun decode(o: JSONObject): Lyrics {
        val instrumental = o.optBoolean("instrumental")
        val syncedText = o.optString(if (o.has("synced")) "synced" else "syncedLyrics")
        val plainText = o.optString(if (o.has("plain")) "plain" else "plainLyrics")
        val synced = if (syncedText.isNullOrBlankJson()) emptyList() else Lrc.parse(syncedText)
        val plain = if (synced.isEmpty() && !plainText.isNullOrBlankJson()) Lrc.plainLines(plainText) else emptyList()
        return Lyrics(synced, plain, instrumental && synced.isEmpty() && plain.isEmpty())
    }

    /** Returns the body for HTTP 200, null for 404, and throws for anything else. */
    private fun request(path: String, params: List<Pair<String, String>>): String? {
        val query = params.joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }
        val conn = URL("$BASE$path?$query").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", USER_AGENT)
            return when (conn.responseCode) {
                HttpURLConnection.HTTP_OK -> conn.inputStream.use { stream ->
                    val bytes = stream.readUpTo(MAX_BODY_BYTES)
                    String(bytes, Charsets.UTF_8)
                }
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> throw IOException("LRCLIB returned HTTP ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val BASE = "https://lrclib.net"
        private const val TIMEOUT_MS = 10_000
        private const val MAX_BODY_BYTES = 512 * 1024
        private const val MAX_LENGTH_DIFF_S = 8
        private const val MISS_TTL_MS = 3L * 24 * 60 * 60 * 1000
        private val USER_AGENT =
            "FrostMusicPlayer/${BuildConfig.VERSION_NAME} (https://github.com/JoeBuildsThings/frost-music-player)"

        /** Changing the title, artist or length makes an old cache entry stale. */
        internal fun cacheKey(track: Track): String =
            "${track.title}\u0000${track.artist}\u0000${track.durationMs / 1000L}"
    }
}

/** org.json turns JSON null into the string "null" through optString. */
private fun String?.isNullOrBlankJson(): Boolean = this == null || isBlank() || this == "null"

internal fun java.io.InputStream.readUpTo(max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8 * 1024)
    var total = 0
    while (total < max) {
        val n = read(buf, 0, minOf(buf.size, max - total))
        if (n < 0) break
        out.write(buf, 0, n)
        total += n
    }
    return out.toByteArray()
}
