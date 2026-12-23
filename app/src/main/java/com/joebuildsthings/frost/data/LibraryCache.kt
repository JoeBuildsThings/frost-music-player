package com.joebuildsthings.frost.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** [current] is false when an older Frost wrote the cache, so songs lack newer details such as genres. */
class CachedLibrary(val tracks: List<Track>, val current: Boolean)

class LibraryCache(private val file: File) {

    constructor(context: Context) : this(File(context.filesDir, FILE_NAME))

    fun load(): List<Track>? = read()?.tracks

    fun read(): CachedLibrary? {
        val text = file.readTextAtomically() ?: return null
        return try {
            // Up to Frost 0.7 the file was a bare list of songs.
            val root = if (text.startsWith("[")) null else JSONObject(text)
            val arr = root?.getJSONArray("tracks") ?: JSONArray(text)
            val out = ArrayList<Track>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Track(
                        id = o.getLong("id"),
                        title = o.getString("t"),
                        artist = o.getString("a"),
                        album = o.getString("al"),
                        albumId = o.getLong("ai"),
                        trackNo = o.getInt("n"),
                        durationMs = o.getLong("d"),
                        folder = o.getString("f"),
                        addedAt = o.optLong("da", 0L),
                        albumArtist = o.optString("aa"),
                        genre = o.optString("g"),
                        year = o.optInt("y", 0),
                        discNo = o.optInt("dn", 0)
                    )
                )
            }
            CachedLibrary(out, root?.optInt("v") == VERSION)
        } catch (e: Exception) {
            null
        }
    }

    @Synchronized
    fun save(tracks: List<Track>) {
        val arr = JSONArray()
        tracks.forEach { t ->
            val o = JSONObject()
                .put("id", t.id)
                .put("t", t.title)
                .put("a", t.artist)
                .put("al", t.album)
                .put("ai", t.albumId)
                .put("n", t.trackNo)
                .put("d", t.durationMs)
                .put("f", t.folder)
                .put("da", t.addedAt)
            if (t.albumArtist.isNotEmpty()) o.put("aa", t.albumArtist)
            if (t.genre.isNotEmpty()) o.put("g", t.genre)
            if (t.year > 0) o.put("y", t.year)
            if (t.discNo > 0) o.put("dn", t.discNo)
            arr.put(o)
        }
        file.writeTextAtomically(JSONObject().put("v", VERSION).put("tracks", arr).toString())
    }

    companion object {
        const val FILE_NAME = "frost_library.json"

        /** Raise this when a scan starts reading something new, so every phone scans once more. */
        private const val VERSION = 2
    }
}
