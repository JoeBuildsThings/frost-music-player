package com.joebuildsthings.frost.ui.pages

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.ArtistItem
import com.joebuildsthings.frost.ui.Art
import com.joebuildsthings.frost.ui.DetailSource
import com.joebuildsthings.frost.ui.ListRow
import com.joebuildsthings.frost.ui.Overlay
import com.joebuildsthings.frost.ui.countOf
import com.joebuildsthings.frost.ui.library.FastScroll
import com.joebuildsthings.frost.ui.library.PageNote
import com.joebuildsthings.frost.ui.library.letterOf

@Composable
fun ArtistsPage(
    vm: FrostViewModel,
    artists: List<ArtistItem>,
    state: LazyListState,
    bottomPad: Dp,
    topPad: Dp,
    onOpen: (Overlay) -> Unit
) {
    if (artists.isEmpty()) {
        PageNote(
            "No artists yet",
            "Artists show up here once Frost finds songs on this phone.",
            topPad, bottomPad, "Scan again", Icons.Rounded.Person
        ) { vm.scan() }
        return
    }
    val letters = remember(artists) { { i: Int -> artists.getOrNull(i)?.let { letterOf(it.name) } } }
    FastScroll(state, topPad, bottomPad, letters) {
        LazyColumn(state = state, contentPadding = PaddingValues(top = topPad, bottom = bottomPad)) {
            items(artists, key = { it.name }) { artist ->
                ListRow(
                    title = artist.name,
                    subtitle = "${countOf(artist.albumCount, "album")}, ${countOf(artist.tracks.size, "song")}",
                    onClick = { onOpen(Overlay.Detail(DetailSource.Artist(artist.name))) }
                ) {
                    Art(rememberCover(artist), 128, Modifier.size(48.dp), 24.dp, name = artist.name)
                }
            }
        }
    }
}

/** The first song may have no cover while a later one does. */
@Composable
private fun rememberCover(artist: ArtistItem): Long = remember(artist) {
    artist.tracks.firstOrNull { it.albumId > 0L }?.albumId ?: 0L
}
