package com.joebuildsthings.frost.playback

import com.joebuildsthings.frost.data.LibrarySnapshot
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.data.Track

/** One entry in the Android Auto browse tree. A playable node carries its [track]. */
data class BrowseNode(
    val id: String,
    val title: String,
    val subtitle: String,
    val track: Track? = null,
    val albumId: Long = 0L
) {
    val playable: Boolean get() = track != null
}

class TreeData(
    val library: LibrarySnapshot,
    val favorites: Set<Long>,
    val recent: List<Long>,
    val playlists: List<Playlist>
) {
    val byId: Map<Long, Track> by lazy { library.tracks.associateBy { it.id } }
}

/**
 * The browse tree that car screens and other media browsers walk. Pure, unit tested.
 *
 * Ids: containers are "songs", "albums", "album/12", "artist/Name", "playlist/abc" and so on.
 * A playable song inside a container is "container|trackId", so tapping it can queue the whole
 * container and start at that song. Plain numeric ids are single songs.
 */
object LibraryTree {
    const val ROOT = "root"
    const val SONGS = "songs"
    const val ALBUMS = "albums"
    const val ARTISTS = "artists"
    const val PLAYLISTS = "playlists"
    const val FAVORITES = "favorites"
    const val RECENT = "recent"
    private const val ALBUM = "album/"
    private const val ARTIST = "artist/"
    private const val PLAYLIST = "playlist/"
    private const val SEP = '|'

    fun playableId(container: String, trackId: Long): String = "$container$SEP$trackId"

    fun trackIdOf(mediaId: String): Long? =
        mediaId.substringAfterLast(SEP).toLongOrNull()

    fun containerOf(mediaId: String): String? =
        if (SEP in mediaId) mediaId.substringBeforeLast(SEP) else null

    fun root(): BrowseNode = BrowseNode(ROOT, "Frost", "")

    fun children(parentId: String, data: TreeData): List<BrowseNode>? = when {
        parentId == ROOT -> listOf(
            BrowseNode(SONGS, "Songs", ""),
            BrowseNode(ALBUMS, "Albums", ""),
            BrowseNode(ARTISTS, "Artists", ""),
            BrowseNode(PLAYLISTS, "Playlists", "")
        )
        parentId == ALBUMS -> data.library.albums.map {
            BrowseNode(ALBUM + it.id, it.name, it.artist, albumId = it.id)
        }
        parentId == ARTISTS -> data.library.artists.map {
            BrowseNode(ARTIST + it.name, it.name, songCount(it.tracks.size))
        }
        parentId == PLAYLISTS -> buildList {
            add(BrowseNode(FAVORITES, "Favorites", songCount(data.favorites.size)))
            add(BrowseNode(RECENT, "Recently played", songCount(data.recent.size)))
            data.playlists.forEach { add(BrowseNode(PLAYLIST + it.id, it.name, songCount(it.trackIds.size))) }
        }
        else -> tracksOf(parentId, data)?.map { songNode(parentId, it) }
    }

    /** The songs a container queues, in play order. Null when the id is not a song container. */
    fun tracksOf(containerId: String, data: TreeData): List<Track>? = when {
        containerId == SONGS -> data.library.tracks
        containerId == FAVORITES -> data.library.tracks.filter { it.id in data.favorites }
        containerId == RECENT -> data.recent.mapNotNull { data.byId[it] }
        containerId.startsWith(ALBUM) -> {
            val id = containerId.removePrefix(ALBUM).toLongOrNull()
            data.library.albums.firstOrNull { it.id == id }?.tracks
        }
        containerId.startsWith(ARTIST) -> {
            val name = containerId.removePrefix(ARTIST)
            data.library.artists.firstOrNull { it.name == name }?.tracks
        }
        containerId.startsWith(PLAYLIST) -> {
            val id = containerId.removePrefix(PLAYLIST)
            data.playlists.firstOrNull { it.id == id }?.trackIds?.mapNotNull { data.byId[it] }
        }
        else -> null
    }

    /** Finds any node by id, for media browsers that ask for one item. */
    fun find(mediaId: String, data: TreeData): BrowseNode? {
        if (mediaId == ROOT) return root()
        children(ROOT, data)?.firstOrNull { it.id == mediaId }?.let { return it }
        val container = containerOf(mediaId)
        val trackId = trackIdOf(mediaId)
        if (container != null && trackId != null) {
            val t = data.byId[trackId] ?: return null
            return songNode(container, t)
        }
        mediaId.toLongOrNull()?.let { id -> return data.byId[id]?.let { songNode(SONGS, it) } }
        listOf(ALBUMS, ARTISTS, PLAYLISTS).forEach { parent ->
            children(parent, data)?.firstOrNull { it.id == mediaId }?.let { return it }
        }
        return null
    }

    /** Simple case insensitive search over titles, artists and albums. */
    fun search(query: String, data: TreeData, limit: Int = 50): List<BrowseNode> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return data.library.tracks.asSequence()
            .filter { q in it.title.lowercase() || q in it.artist.lowercase() || q in it.album.lowercase() }
            .take(limit)
            .map { songNode(SONGS, it) }
            .toList()
    }

    private fun songNode(container: String, t: Track) =
        BrowseNode(playableId(container, t.id), t.title, t.artist, track = t, albumId = t.albumId)

    private fun songCount(n: Int) = if (n == 1) "1 song" else "$n songs"
}
