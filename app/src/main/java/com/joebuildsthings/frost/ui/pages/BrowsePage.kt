package com.joebuildsthings.frost.ui.pages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.ArtistItem
import com.joebuildsthings.frost.ui.BrowseBy
import com.joebuildsthings.frost.ui.DetailSource
import com.joebuildsthings.frost.ui.EmptyNote
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.IconBlock
import com.joebuildsthings.frost.ui.ListRow
import com.joebuildsthings.frost.ui.Overlay
import com.joebuildsthings.frost.ui.Segments
import com.joebuildsthings.frost.ui.countOf
import com.joebuildsthings.frost.ui.library.Collage
import com.joebuildsthings.frost.ui.library.collageOf
import com.joebuildsthings.frost.ui.library.sharedNamePlaces

/** The ways in that are not a tab of their own. */
@Composable
fun BrowsePage(
    vm: FrostViewModel,
    artists: List<ArtistItem>,
    artistState: LazyListState,
    state: LazyListState,
    bottomPad: Dp,
    topPad: Dp,
    onBrowse: (BrowseBy) -> Unit,
    onOpen: (Overlay) -> Unit
) {
    val folders = vm.folders
    val genres = vm.genres
    val places = remember(folders) { sharedNamePlaces(folders.map { it.path }) }

    val by = vm.browseBy
    val switch: @Composable () -> Unit = {
        Segments(
            BrowseBy.entries.map { it to it.label },
            by,
            onBrowse,
            Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp)
        )
    }
    if (by == BrowseBy.ARTISTS && artists.isNotEmpty()) {
        ArtistsList(artists, artistState, bottomPad, topPad, onOpen, switch)
        return
    }
    LazyColumn(state = state, contentPadding = PaddingValues(top = topPad, bottom = bottomPad)) {
        item(key = "switch") { switch() }
        when {
            by == BrowseBy.ARTISTS -> note(
                "No artists yet",
                "Artists show up here once Frost finds songs on this phone.",
                FrostIcons.Artist
            )
            by == BrowseBy.GENRES && genres.isEmpty() -> note(
                "No genres to show",
                if (vm.tracks.isEmpty()) {
                    "Genres show up here once Frost finds songs on this phone."
                } else {
                    "Frost reads the genre stored inside each music file, and yours carry none. Folders still work."
                },
                FrostIcons.Genre
            )
            by == BrowseBy.GENRES -> items(genres, key = { "g:" + it.name }) { genre ->
                ListRow(
                    title = genre.name,
                    subtitle = countOf(genre.tracks.size, "song"),
                    onClick = { onOpen(Overlay.Detail(DetailSource.Genre(genre.name))) }
                ) {
                    Collage(remember(genre) { collageOf(genre.tracks) }, FrostIcons.Genre)
                }
            }
            folders.isEmpty() -> note(
                "No folders to show",
                "Folders with music show up here. Hidden ones can be turned back on in settings.",
                FrostIcons.Folder
            )
            else -> items(folders, key = { it.path }) { folder ->
                val songs = countOf(folder.tracks.size, "song")
                ListRow(
                    title = folder.name,
                    subtitle = places[folder.path]?.let { "$songs, in $it" } ?: songs,
                    onClick = { onOpen(Overlay.Detail(DetailSource.Folder(folder.path))) }
                ) {
                    IconBlock(FrostIcons.Folder)
                }
            }
        }
    }
}

private fun LazyListScope.note(
    title: String,
    body: String,
    icon: ImageVector
) {
    item(key = "note") {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp)
        ) { EmptyNote(title, body, icon = icon) }
    }
}
