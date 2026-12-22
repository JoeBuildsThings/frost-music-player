package com.joebuildsthings.frost.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.AlbumItem
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.data.artistNames
import com.joebuildsthings.frost.ui.DetailSource
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.LocalOpen
import com.joebuildsthings.frost.ui.Overlay
import com.joebuildsthings.frost.ui.countOf
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted

/** Everything a page about one album, artist, genre, folder or playlist shows. */
internal class Detail(
    val title: String,
    val tracks: List<Track>,
    val icon: ImageVector,
    /** Covers above the title. Empty for pages that open with their title alone. */
    val covers: List<Long> = emptyList(),
    /** Set on albums, where it links to the artist's page unless several artists share the album. */
    val artist: String? = null,
    val albums: List<AlbumItem> = emptyList(),
    val place: String? = null,
    val emptyTitle: String = "Nothing here any more",
    val emptyBody: String = "These songs were removed from this phone or hidden in settings."
) {
    val numbered: Boolean get() = artist != null
    val discs: Boolean = numbered && tracks.distinctBy { it.disc }.size > 1

    val facts: String = buildList {
        if (albums.isNotEmpty()) add(countOf(albums.size, "album"))
        add(countOf(tracks.size, "song"))
        add(lengthOf(tracks))
        if (numbered) tracks.maxOfOrNull { it.year }?.takeIf { it > 0 }?.let { add("$it") }
        if (place != null) add("in $place")
    }.joinToString(", ")
}

/** Files that do not say belong to the first disc. */
internal val Track.disc: Int get() = discNo.coerceAtLeast(1)

/** Rebuilt only when the part of the library it shows changes, never while scrolling. */
@Composable
internal fun rememberDetail(source: DetailSource, vm: FrostViewModel): Detail = when (source) {
    is DetailSource.Album -> remember(source, vm.albums) {
        val album = vm.albums.firstOrNull { it.id == source.id }
        // Sorted again here so discs stay together. The sort is stable, so tracks keep their order.
        val tracks = album?.tracks.orEmpty().sortedBy { it.disc }
        Detail(album?.name ?: "Album", tracks, FrostIcons.Album, listOf(source.id), album?.artist.orEmpty())
    }
    is DetailSource.Artist -> remember(source, vm.artists, vm.albums) {
        val tracks = vm.artistNamed(source.name)?.tracks.orEmpty()
        val ids = tracks.mapTo(HashSet()) { it.albumId }
        Detail(source.name, tracks, Icons.Rounded.Person, albums = vm.albums.filter { it.id in ids })
    }
    is DetailSource.Genre -> remember(source, vm.genres) {
        Detail(source.name, vm.genres.firstOrNull { it.name == source.name }?.tracks.orEmpty(), FrostIcons.MusicNote)
    }
    is DetailSource.Folder -> remember(source, vm.folders) {
        val folder = vm.folders.firstOrNull { it.path == source.path }
        Detail(folder?.name ?: "Folder", folder?.tracks.orEmpty(), FrostIcons.Folder, place = placeOf(source.path))
    }
    is DetailSource.Playlist -> remember(source, vm.playlists, vm.tracks) {
        val playlist = vm.playlists.firstOrNull { it.id == source.id }
        val tracks = songsOf(playlist?.trackIds.orEmpty(), vm.tracks)
        Detail(
            playlist?.name ?: "Playlist", tracks, FrostIcons.QueueMusic, collageOf(tracks),
            emptyTitle = "No songs yet",
            emptyBody = "Open the menu beside any song and choose Add to playlist."
        )
    }
    DetailSource.Favorites -> remember(vm.favorites, vm.tracks) {
        val favorites = vm.favorites
        Detail(
            "Favorites", vm.tracks.filter { it.id in favorites }, Icons.Rounded.FavoriteBorder,
            emptyTitle = "No favorites yet",
            emptyBody = "Tap the heart on a song you love and it shows up here."
        )
    }
    DetailSource.Recent -> remember(vm.recent, vm.tracks) {
        Detail(
            "Recently played", songsOf(vm.recent, vm.tracks), FrostIcons.History,
            emptyTitle = "Nothing played yet",
            emptyBody = "Songs show up here once you have listened to them."
        )
    }
    DetailSource.MostPlayed -> remember(vm.plays, vm.tracks) {
        val plays = vm.plays
        val tracks = vm.tracks
            .filter { (plays[it.id] ?: 0) > 0 }
            .sortedByDescending { plays[it.id] ?: 0 }
            .take(50)
        Detail(
            "Most played", tracks, FrostIcons.MostPlayed,
            emptyTitle = "Nothing played yet",
            emptyBody = "The songs you play most show up here."
        )
    }
    DetailSource.Added -> remember(vm.tracks) {
        Detail(
            "Recently added", vm.tracks.sortedByDescending { it.addedAt }.take(100), FrostIcons.Added,
            emptyTitle = "No songs yet",
            emptyBody = "Music you copy to this phone shows up here, newest first."
        )
    }
}

private fun songsOf(ids: List<Long>, library: List<Track>): List<Track> {
    val wanted = ids.toHashSet()
    val byId = library.filter { it.id in wanted }.associateBy { it.id }
    return ids.distinct().mapNotNull { byId[it] }
}

/** Cover, title, facts, and one row to play from. [onTitle] reports where the title ends on screen. */
@Composable
internal fun DetailHeader(detail: Detail, vm: FrostViewModel, onTitle: (Float) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val beside = maxWidth >= 560.dp && detail.covers.isNotEmpty()
        val cover = if (beside) 200.dp else minOf(maxWidth - 96.dp, LocalConfiguration.current.screenHeightDp.dp * 0.34f, 264.dp)
        if (beside) {
            Row(
                Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Collage(detail.covers, detail.icon, cover, 12.dp)
                Column(Modifier.weight(1f)) { Words(detail, vm, onTitle) }
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                if (detail.covers.isNotEmpty()) {
                    Column(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp, bottom = 20.dp)) {
                        Collage(detail.covers, detail.icon, cover, 12.dp)
                    }
                }
                Words(detail, vm, onTitle)
            }
        }
    }
}

@Composable
private fun Words(detail: Detail, vm: FrostViewModel, onTitle: (Float) -> Unit) {
    Text(
        detail.title,
        color = Ink,
        style = FrostType.page,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .onGloballyPositioned { onTitle(it.boundsInRoot().bottom) }
            .semantics { heading() }
    )
    if (!detail.artist.isNullOrEmpty()) ArtistLinks(detail.artist, vm)
    PlayControls(detail.tracks, vm) {
        Text(detail.facts, color = InkMuted, style = FrostType.body, modifier = Modifier.weight(1f))
    }
}

/** Everybody an album credits, each opening their own page. Names without a page are plain text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtistLinks(credit: String, vm: FrostViewModel) {
    val open = LocalOpen.current
    val names = remember(credit, vm.artists) { artistNames(credit).map { it to (vm.artistNamed(it) != null) } }
    FlowRow(Modifier.padding(horizontal = 14.dp)) {
        names.forEachIndexed { i, (name, known) ->
            Text(
                if (i < names.lastIndex) "$name," else name,
                color = Ink,
                style = FrostType.row,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = known, role = Role.Button) {
                        open(Overlay.Detail(DetailSource.Artist(name)))
                    }
                    .padding(horizontal = 6.dp, vertical = 13.dp)
            )
        }
    }
}
