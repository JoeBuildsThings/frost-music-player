package com.joebuildsthings.frost.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.library.AlbumTile
import com.joebuildsthings.frost.ui.library.DetailHeader
import com.joebuildsthings.frost.ui.library.GlassBar
import com.joebuildsthings.frost.ui.library.PageNote
import com.joebuildsthings.frost.ui.library.PlaylistMenu
import com.joebuildsthings.frost.ui.library.SongRow
import com.joebuildsthings.frost.ui.library.disc
import com.joebuildsthings.frost.ui.library.rememberDetail
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun DetailScreen(source: DetailSource, vm: FrostViewModel, bottomPad: Dp, onBack: () -> Unit) {
    val detail = rememberDetail(source, vm)
    val tracks = detail.tracks
    val open = LocalOpen.current
    val density = LocalDensity.current
    val haze = rememberHazeState()
    val list = rememberLazyListState()
    val playlist = (source as? DetailSource.Playlist)?.let { s -> vm.playlists.firstOrNull { it.id == s.id } }
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    var menuPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var barPx by remember { mutableIntStateOf(0) }
    var titleEnd by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val lifted by remember { derivedStateOf { list.canScrollBackward } }
    // The bar takes over the title at the moment the big one has left the screen.
    val titleGone by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || titleEnd < barPx } }
    val topPad = with(density) { barPx.toDp() }
    SelectableSongs(tracks)

    Box(Modifier.fillMaxSize()) {
        if (!vm.scanned) {
            FrostLoadingList(topPad)
        } else if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize()) {
                PageNote(detail.emptyTitle, detail.emptyBody, topPad, bottomPad, icon = detail.icon)
            }
        } else {
            LazyColumn(
                Modifier.hazeSource(haze),
                state = list,
                contentPadding = PaddingValues(top = topPad, bottom = bottomPad)
            ) {
                item(key = "header") { DetailHeader(detail, vm) { titleEnd = it } }
                if (detail.albums.isNotEmpty()) {
                    item(key = "albums") {
                        SectionTitle("Albums")
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp)) {
                            items(detail.albums, key = { it.id }) { album ->
                                AlbumTile(album, Modifier.width(156.dp), countOf(album.tracks.size, "song")) {
                                    open(Overlay.Detail(DetailSource.Album(album.id)))
                                }
                            }
                        }
                    }
                    item(key = "songs") { SectionTitle("Songs") }
                }
                itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                    if (detail.discs && (index == 0 || tracks[index - 1].disc != track.disc)) {
                        SectionTitle("Disc ${track.disc}")
                    }
                    SongRow(
                        track,
                        vm,
                        onPlay = { vm.play(tracks, index) },
                        onMore = { menuTrack = track },
                        playlistId = playlist?.id,
                        number = if (detail.numbered) track.trackNo else null,
                        // On an album the artist is only worth a line when it is somebody else.
                        detail = if (detail.numbered && track.artist == detail.artist) "" else track.artist
                    )
                }
            }
        }

        GlassBar(haze, lifted && tracks.isNotEmpty(), Modifier.onSizeChanged { barPx = it.height }) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconAction(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    if (titleGone || tracks.isEmpty()) {
                        Text(detail.title, color = Ink, style = FrostType.section, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (playlist != null && !LocalSelection.current.active) {
                    IconAction(Icons.Rounded.MoreVert, "More options for ${playlist.name}", { menuPlaylist = playlist })
                }
            }
        }
    }
    menuTrack?.let { TrackMenu(it, vm, onDismiss = { menuTrack = null }, playlistId = playlist?.id) }
    PlaylistMenu(vm, menuPlaylist, onClose = { menuPlaylist = null }, onDeleted = onBack)
}
