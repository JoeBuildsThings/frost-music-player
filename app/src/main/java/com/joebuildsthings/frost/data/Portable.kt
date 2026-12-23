package com.joebuildsthings.frost.data

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** A song's info as the user corrected it inside Frost. Null fields keep the file's own tags. */
@Immutable
data class TrackEdit(val title: String?, val artist: String?, val album: String?) {
    val isEmpty: Boolean get() = title == null && artist == null && album == null
}

/** Applies Frost side edits to raw MediaStore tracks. */
fun applyEdits(raw: List<Track>, edits: Map<Long, TrackEdit>): List<Track> {
    if (edits.isEmpty()) return raw
    return raw.map { t ->
        val e = edits[t.id] ?: return@map t
        t.copy(
            title = e.title ?: t.title,
            artist = e.artist ?: t.artist,
            album = e.album ?: t.album
        )
    }
}

/**
 * Matches songs by their tags rather than MediaStore ids, because ids change after a factory
 * reset, a new phone or a rescan. Pure, unit tested.
 */
class TrackMatcher(library: List<Track>) {
    private val byTitleArtist: Map<String, List<Track>> = library.groupBy { key(it.title, it.artist) }
    private val byTitle: Map<String, List<Track>> = library.groupBy { norm(it.title) }

    fun find(title: String, artist: String?, album: String?, durationS: Int?): Track? {
        lookUp(title, artist, album, durationS)?.let { return it }
        // Backups from before Frost read file names hold "Artist - Song" as the title.
        if (artist != null && artist != UNKNOWN_ARTIST) return null
        val named = FileName.parse(title) ?: return null
        val by = named.artist ?: UNKNOWN_ARTIST
        return lookUp(named.title, by, album, durationS)?.takeIf { norm(it.artist) == norm(by) }
    }

    private fun lookUp(title: String, artist: String?, album: String?, durationS: Int?): Track? {
        val exact = if (artist != null) byTitleArtist[key(title, artist)].orEmpty() else emptyList()
        val pool = exact.ifEmpty { byTitle[norm(title)].orEmpty() }
        if (pool.isEmpty()) return null
        if (pool.size == 1) {
            val only = pool.first()
            if (exact.isEmpty() && durationS != null && only.durationMs > 0L &&
                abs(only.durationMs / 1000L - durationS) > 10
            ) {
                return null
            }
            return only
        }
        return pool.minByOrNull { t ->
            val albumMiss = if (album != null && norm(t.album) != norm(album)) 1000L else 0L
            val lengthGap = if (durationS != null) abs(t.durationMs / 1000L - durationS) else 0L
            albumMiss + lengthGap
        }
    }

    companion object {
        fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }
        private fun key(title: String, artist: String) = norm(title) + "\u0000" + norm(artist)
    }
}

/** Everything a backup brings back, already matched to songs on this phone. */
class RestoredData(
    val favorites: Set<Long>,
    val playlists: List<Pair<String, List<Long>>>,
    val plays: Map<Long, Int>,
    val recent: List<Long>,
    val edits: Map<Long, TrackEdit>,
    val excluded: Set<String>,
    val minSeconds: Int?,
    val sortMode: Int?,
    val settings: JSONObject?,
    val matched: Int,
    val missed: Int
)

/**
 * Frost backup files. Songs are stored by title, artist, album and length so a backup still
 * works on a new phone. Pure, unit tested.
 */
object BackupCodec {
    const val FORMAT = "frost.backup"
    const val VERSION = 1

    fun encode(data: UserData, raw: Map<Long, Track>, settings: JSONObject, nowMs: Long): String {
        fun ref(id: Long): JSONObject? = raw[id]?.let { t ->
            JSONObject().put("t", t.title).put("a", t.artist).put("al", t.album).put("d", t.durationMs / 1000L)
        }
        fun refs(ids: Iterable<Long>) = JSONArray().also { arr -> ids.forEach { id -> ref(id)?.let { arr.put(it) } } }

        val root = JSONObject()
        root.put("format", FORMAT).put("version", VERSION).put("exportedAt", nowMs)
        root.put("favorites", refs(data.favorites))
        root.put("recent", refs(data.recent))
        root.put("playlists", JSONArray().also { arr ->
            data.playlists.forEach { p -> arr.put(JSONObject().put("name", p.name).put("songs", refs(p.trackIds))) }
        })
        root.put("plays", JSONArray().also { arr ->
            data.plays.forEach { (id, n) -> ref(id)?.let { arr.put(it.put("n", n)) } }
        })
        root.put("edits", JSONArray().also { arr ->
            data.edits.forEach { (id, e) ->
                ref(id)?.let { o ->
                    e.title?.let { o.put("et", it) }
                    e.artist?.let { o.put("ea", it) }
                    e.album?.let { o.put("eal", it) }
                    arr.put(o)
                }
            }
        })
        root.put("excluded", JSONArray(data.excluded.toList()))
        root.put("minSeconds", data.minSeconds)
        root.put("sort", data.sortMode)
        root.put("settings", settings)
        return root.toString(2)
    }

    /** Throws IllegalArgumentException when the file is not a Frost backup. */
    fun decode(text: String, library: List<Track>): RestoredData {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IllegalArgumentException("Not a Frost backup", e)
        }
        if (root.optString("format") != FORMAT) throw IllegalArgumentException("Not a Frost backup")
        if (root.optInt("version", 0) > VERSION) throw IllegalArgumentException("Backup from a newer Frost")

        val matcher = TrackMatcher(library)
        var matched = 0
        var missed = 0
        fun resolve(o: JSONObject?): Long? {
            if (o == null) return null
            val title = o.optString("t")
            if (title.isEmpty()) return null
            val t = matcher.find(
                title,
                o.optString("a").ifEmpty { null },
                o.optString("al").ifEmpty { null },
                if (o.has("d")) o.optInt("d") else null
            )
            if (t == null) missed++ else matched++
            return t?.id
        }
        fun resolveAll(arr: JSONArray?): List<Long> {
            if (arr == null) return emptyList()
            val out = ArrayList<Long>(arr.length())
            for (i in 0 until arr.length()) resolve(arr.optJSONObject(i))?.let { if (it !in out) out.add(it) }
            return out
        }

        val favorites = resolveAll(root.optJSONArray("favorites")).toSet()
        val recent = resolveAll(root.optJSONArray("recent"))
        val playlists = ArrayList<Pair<String, List<Long>>>()
        root.optJSONArray("playlists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val name = p.optString("name").trim()
                if (name.isEmpty()) continue
                playlists.add(name to resolveAll(p.optJSONArray("songs")))
            }
        }
        val plays = HashMap<Long, Int>()
        root.optJSONArray("plays")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = resolve(o) ?: continue
                plays[id] = maxOf(plays[id] ?: 0, o.optInt("n", 0))
            }
        }
        val edits = HashMap<Long, TrackEdit>()
        root.optJSONArray("edits")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = resolve(o) ?: continue
                val e = TrackEdit(
                    o.optString("et").ifEmpty { null },
                    o.optString("ea").ifEmpty { null },
                    o.optString("eal").ifEmpty { null }
                )
                if (!e.isEmpty) edits[id] = e
            }
        }
        val excluded = LinkedHashSet<String>()
        root.optJSONArray("excluded")?.let { arr ->
            for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotEmpty() }?.let { excluded.add(it) }
        }
        return RestoredData(
            favorites = favorites,
            playlists = playlists,
            plays = plays,
            recent = recent,
            edits = edits,
            excluded = excluded,
            minSeconds = if (root.has("minSeconds")) root.optInt("minSeconds") else null,
            sortMode = if (root.has("sort")) root.optInt("sort") else null,
            settings = root.optJSONObject("settings"),
            matched = matched,
            missed = missed
        )
    }
}

data class M3uEntry(val path: String?, val title: String?, val artist: String?, val durationS: Int?)

/** Extended M3U playlists, readable by most players. Pure, unit tested. */
object M3u {

    fun write(entries: List<Pair<Track, String?>>): String = buildString {
        append("#EXTM3U\n")
        entries.forEach { (t, path) ->
            append("#EXTINF:").append(t.durationMs / 1000L).append(',').append(oneLine(t.title)).append('\n')
            append("#EXTART:").append(oneLine(t.artist)).append('\n')
            append("#EXTALB:").append(oneLine(t.album)).append('\n')
            append(path ?: oneLine(t.title)).append('\n')
        }
    }

    fun read(text: String): List<M3uEntry> {
        val out = ArrayList<M3uEntry>()
        var duration: Int? = null
        var title: String? = null
        var artist: String? = null
        text.removePrefix("\uFEFF").lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val body = line.substring(8)
                    val comma = body.indexOf(',')
                    duration = body.substring(0, if (comma < 0) body.length else comma).trim()
                        .substringBefore(' ').toIntOrNull()?.takeIf { it > 0 }
                    val name = if (comma < 0) "" else body.substring(comma + 1).trim()
                    // Many apps write "Artist - Title" here.
                    val split = name.indexOf(" - ")
                    if (split > 0) {
                        artist = name.substring(0, split).trim()
                        title = name.substring(split + 3).trim()
                    } else {
                        title = name.ifEmpty { null }
                    }
                }
                line.startsWith("#EXTART:", ignoreCase = true) -> artist = line.substring(8).trim().ifEmpty { null }
                line.startsWith("#") -> Unit
                else -> {
                    out.add(M3uEntry(line, title, artist, duration))
                    duration = null
                    title = null
                    artist = null
                }
            }
        }
        return out
    }

    /**
     * Maps entries to songs on this phone: by full path, then by file name, then by tags.
     * [paths] maps track ids to their file paths.
     */
    fun match(entries: List<M3uEntry>, library: List<Track>, paths: Map<Long, String>): List<Long> {
        val byPath = HashMap<String, Long>()
        val byName = HashMap<String, Long>()
        paths.forEach { (id, p) ->
            byPath[p.lowercase()] = id
            val name = fileName(p).lowercase()
            if (name !in byName) byName[name] = id
        }
        val matcher = TrackMatcher(library)
        val out = ArrayList<Long>()
        entries.forEach { e ->
            val path = e.path?.replace('\\', '/')
            val id = path?.let { byPath[it.lowercase()] }
                ?: path?.let { p -> byPath.entries.firstOrNull { it.key.endsWith("/" + p.lowercase().trimStart('.', '/')) }?.value }
                ?: path?.let { byName[fileName(it).lowercase()] }
                ?: e.title?.let { matcher.find(it, e.artist, null, e.durationS)?.id }
                ?: path?.let { p -> matcher.find(fileName(p).substringBeforeLast('.'), e.artist, null, e.durationS)?.id }
            if (id != null && id !in out) out.add(id)
        }
        return out
    }

    fun nameFromFile(displayName: String?): String =
        displayName?.substringBeforeLast('.')?.trim()?.ifEmpty { null } ?: "Imported playlist"

    private fun fileName(path: String) = path.substringAfterLast('/')

    private fun oneLine(s: String) = s.replace('\n', ' ').replace('\r', ' ')
}
