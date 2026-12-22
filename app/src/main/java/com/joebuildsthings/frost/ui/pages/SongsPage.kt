package com.joebuildsthings.frost.ui.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.SortMode
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.GhostButton
import com.joebuildsthings.frost.ui.LocalSelection
import com.joebuildsthings.frost.ui.Overlay
import com.joebuildsthings.frost.ui.SelectableSongs
import com.joebuildsthings.frost.ui.TrackMenu
import com.joebuildsthings.frost.ui.library.FastScroll
import com.joebuildsthings.frost.ui.library.PageNote
import com.joebuildsthings.frost.ui.library.PlayControls
import com.joebuildsthings.frost.ui.library.SongRow
import com.joebuildsthings.frost.ui.library.SortChoices
import com.joebuildsthings.frost.ui.library.SortSheet
import com.joebuildsthings.frost.ui.library.filed
import com.joebuildsthings.frost.ui.library.letterOf
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink

private const val SHOW_ALL = "Show all songs"

/** The songs the current choice of All, Played or Favorites leaves in the list. */
@Composable
internal fun rememberShownSongs(vm: FrostViewModel): List<Track> {
    val library = vm.tracks
    val sort = vm.sortMode
    val all = remember(library, sort) {
        when (sort) {
            SortMode.RECENTLY_ADDED -> library
            SortMode.ARTIST -> filed(filed(library) { it.title }) { it.artist }
            else -> filed(library) { it.title }
        }
    }
    return when (vm.songFilter) {
        1 -> {
            val plays = vm.plays
            remember(all, plays) { all.filter { (plays[it.id] ?: 0) > 0 } }
        }
        2 -> {
            val favorites = vm.favorites
            remember(all, favorites) { all.filter { it.id in favorites } }
        }
        else -> all
    }
}

@Composable
fun SongsPage(
    vm: FrostViewModel,
    tracks: List<Track>,
    state: LazyListState,
    bottomPad: Dp,
    topPad: Dp,
    onOpen: (Overlay) -> Unit
) {
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    var sorting by remember { mutableStateOf(false) }
    val sort = vm.sortMode
    SelectableSongs(tracks)

    when {
        vm.tracks.isEmpty() -> NoSongs(vm, topPad, bottomPad, onOpen)

        tracks.isEmpty() && vm.songFilter == 2 -> PageNote(
            "No favorites yet",
            "Tap the heart on a song you love and it shows up here.",
            topPad, bottomPad, SHOW_ALL, FrostIcons.FavoriteBorder
        ) { vm.updateFilter(0) }

        tracks.isEmpty() -> PageNote(
            "Nothing played yet",
            "Songs show up here once you have listened to them.",
            topPad, bottomPad, SHOW_ALL, FrostIcons.History
        ) { vm.updateFilter(0) }

        else -> FastScroll(state, topPad, bottomPad, letters(tracks, sort)) {
            LazyColumn(state = state, contentPadding = PaddingValues(top = topPad, bottom = bottomPad)) {
                item(key = "controls") {
                    PlayControls(tracks, vm) { SortButton(sort) { sorting = true } }
                }
                itemsIndexed(tracks, key = { _, t -> t.id }, contentType = { _, _ -> "song" }) { index, track ->
                    SongRow(track, vm, onPlay = { vm.play(tracks, index) }, onMore = { menuTrack = track })
                }
                if (vm.songFilter != 0) {
                    item(key = "all") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) { GhostButton(SHOW_ALL, { vm.updateFilter(0) }) }
                    }
                }
            }
        }
    }
    if (sorting) SortSheet(vm) { sorting = false }
    menuTrack?.let { TrackMenu(it, vm, onDismiss = { menuTrack = null }) }
}

/** Nothing to play, and what to do about it. */
@Composable
internal fun NoSongs(vm: FrostViewModel, topPad: Dp, bottomPad: Dp, onOpen: (Overlay) -> Unit) {
    if (vm.allFolders.isNotEmpty()) {
        PageNote(
            "All your songs are hidden",
            "Every folder with music is turned off. Turn one back on in settings.",
            topPad, bottomPad, "Open settings", FrostIcons.Folder
        ) { onOpen(Overlay.Settings) }
    } else {
        PageNote(
            "No songs yet",
            "Frost plays music files stored on this phone. Copy some over, then scan again.",
            topPad, bottomPad, "Scan again"
        ) { vm.scan() }
    }
}

/** Letters for the scroller, or null for the date order, which has none. Item 0 is the row of controls. */
@Composable
private fun letters(tracks: List<Track>, sort: Int): ((Int) -> String?)? = remember(tracks, sort) {
    if (sort == SortMode.RECENTLY_ADDED) {
        null
    } else {
        { item ->
            tracks.getOrNull((item - 1).coerceAtLeast(0))?.let { letterOf(if (sort == SortMode.ARTIST) it.artist else it.title) }
        }
    }
}

@Composable
private fun RowScope.SortButton(sort: Int, onClick: () -> Unit) {
    val name = SortChoices.first { it.first == sort }.second
    // Shifted by its own padding, so the icon lines up with the covers and the press shape still has air.
    Box(Modifier.weight(1f).offset(x = (-12).dp)) {
        Row(
            Modifier
                .clip(CircleShape)
                .clickable(
                    enabled = !LocalSelection.current.active,
                    onClickLabel = "Change the order or what is shown",
                    role = Role.Button,
                    onClick = onClick
                )
                .heightIn(min = 48.dp)
                .padding(start = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(FrostIcons.Sort, contentDescription = "Sorted by", tint = Ink, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(name, color = Ink, style = FrostType.button, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
