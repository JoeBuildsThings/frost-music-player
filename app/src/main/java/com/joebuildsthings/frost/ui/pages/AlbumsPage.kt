package com.joebuildsthings.frost.ui.pages

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.AlbumItem
import com.joebuildsthings.frost.ui.DetailSource
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.Overlay
import com.joebuildsthings.frost.ui.library.AlbumTile
import com.joebuildsthings.frost.ui.library.FastScroll
import com.joebuildsthings.frost.ui.library.PageNote
import com.joebuildsthings.frost.ui.library.letterOf

/** Two columns on any phone held upright, more as soon as there is room for them. */
private val AlbumColumns = GridCells.Adaptive(132.dp)

@Composable
fun AlbumsPage(
    vm: FrostViewModel,
    albums: List<AlbumItem>,
    state: LazyGridState,
    bottomPad: Dp,
    topPad: Dp,
    onOpen: (Overlay) -> Unit
) {
    if (albums.isEmpty()) {
        PageNote(
            "No albums yet",
            "Albums show up here once Frost finds songs on this phone.",
            topPad, bottomPad, "Scan again", FrostIcons.Album
        ) { vm.scan() }
        return
    }
    val letters = remember(albums) { { i: Int -> albums.getOrNull(i)?.let { letterOf(it.name) } } }
    FastScroll(state, topPad, bottomPad, letters) {
        LazyVerticalGrid(
            columns = AlbumColumns,
            state = state,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topPad, bottom = bottomPad)
        ) {
            items(albums, key = { it.id }) { album ->
                AlbumTile(album) { onOpen(Overlay.Detail(DetailSource.Album(album.id))) }
            }
        }
    }
}
