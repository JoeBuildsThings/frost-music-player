package com.joebuildsthings.frost.data

/** Everything the library tabs show, derived in one pass from the raw MediaStore scan. */
class LibrarySnapshot(
    val tracks: List<Track>,
    val albums: List<AlbumItem>,
    val artists: List<ArtistItem>,
    val folders: List<FolderItem>,
    val allFolders: List<FolderItem>,
    val genres: List<GenreItem> = emptyList()
)

object SortMode {
    const val TITLE = 0
    const val RECENTLY_ADDED = 1
    const val ARTIST = 2
}

/** Pure and side effect free, so it runs on Dispatchers.Default and is unit tested on the JVM. */
object LibraryBuilder {

    fun build(raw: List<Track>, excluded: Set<String>, minSeconds: Int, sort: Int): LibrarySnapshot {
        val minMs = minSeconds * 1000L
        val longEnough = raw.filter { it.durationMs >= minMs }
        val filtered = longEnough.filter { it.folder !in excluded }
        val kept = when (sort) {
            SortMode.RECENTLY_ADDED -> filtered.sortedByDescending { it.addedAt }
            SortMode.ARTIST -> filtered.sortedWith(
                compareBy<Track>({ it.artist.lowercase() }, { it.title.lowercase() })
            )
            else -> filtered.sortedBy { it.title.lowercase() }
        }

        val albums = kept.groupBy { it.albumId }.map { (id, list) ->
            val sorted = list.sortedWith(
                // Songs that name no disc belong with the first one.
                compareBy<Track>({ it.discNo.coerceAtLeast(1) }, { it.trackNo }, { it.title.lowercase() })
            )
            AlbumItem(id, sorted.first().album, albumArtistOf(sorted), sorted)
        }.sortedBy { it.name.lowercase() }

        val artists = groupByName(kept) { t -> artistNames(t.artist).ifEmpty { listOf(UNKNOWN_ARTIST) } }
            .map { (name, list) -> ArtistItem(name, list.map { it.albumId }.distinct().size, list) }

        val genres = groupByName(kept) { t -> listOf(t.genre).filter { it.isNotBlank() } }
            .map { (name, list) -> GenreItem(name, list) }

        return LibrarySnapshot(kept, albums, artists, folderItems(kept), folderItems(longEnough), genres)
    }

    /**
     * Lists songs under every name [names] gives, sorted by name. Spellings that differ only by
     * case merge, and the one most songs use is shown.
     */
    private fun groupByName(tracks: List<Track>, names: (Track) -> List<String>): List<Pair<String, List<Track>>> {
        val songs = HashMap<String, MutableList<Track>>()
        val spellings = HashMap<String, MutableMap<String, Int>>()
        tracks.forEach { t ->
            names(t).forEach { raw ->
                val name = raw.trim()
                val key = nameKey(name)
                songs.getOrPut(key) { ArrayList() }.add(t)
                val counts = spellings.getOrPut(key) { LinkedHashMap() }
                counts[name] = (counts[name] ?: 0) + 1
            }
        }
        return songs.keys.sorted().map { key -> spellings.getValue(key).maxBy { it.value }.key to songs.getValue(key) }
    }

    /** The album artist tag wins. Without one, the artists every song on the album shares. */
    private fun albumArtistOf(tracks: List<Track>): String {
        val tagged = tracks.map { it.albumArtist }.filter { it.isNotBlank() }
        if (tagged.isNotEmpty()) {
            val name = tagged.groupingBy { it }.eachCount().maxBy { it.value }.key
            return if (nameKey(name) == nameKey(VARIOUS_ARTISTS)) VARIOUS_ARTISTS else name
        }
        val credited = tracks.map { it.artist }.distinct()
        if (credited.size == 1) return credited.first()
        val shared = credited.map { artistNames(it) }.reduce { left, right ->
            val keys = right.map(::nameKey).toSet()
            left.filter { nameKey(it) in keys }
        }
        return shared.joinToString(" / ").ifEmpty { VARIOUS_ARTISTS }
    }

    private fun folderItems(src: List<Track>): List<FolderItem> =
        src.groupBy { it.folder }.map { (path, list) ->
            FolderItem(
                path,
                path.substringAfterLast('/').ifEmpty { "Root" },
                list.sortedBy { it.title.lowercase() }
            )
        }.sortedBy { it.name.lowercase() }
}
