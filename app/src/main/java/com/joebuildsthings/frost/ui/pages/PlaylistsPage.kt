package com.joebuildsthings.frost.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.ui.DetailSource
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.IconBlock
import com.joebuildsthings.frost.ui.ListRow
import com.joebuildsthings.frost.ui.NameDialog
import com.joebuildsthings.frost.ui.Overlay
import com.joebuildsthings.frost.ui.SectionTitle
import com.joebuildsthings.frost.ui.countOf
import com.joebuildsthings.frost.ui.library.Collage
import com.joebuildsthings.frost.ui.library.PlaylistMenu
import com.joebuildsthings.frost.ui.library.collageOf
import com.joebuildsthings.frost.ui.theme.AccentTint
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Heart
import com.joebuildsthings.frost.ui.theme.Ink

@Composable
fun PlaylistsPage(vm: FrostViewModel, state: LazyListState, bottomPad: Dp, topPad: Dp, onOpen: (Overlay) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Playlist?>(null) }
    val library = vm.tracks
    val byId = remember(library) { library.associateBy { it.id } }

    LazyColumn(state = state, contentPadding = PaddingValues(top = topPad, bottom = bottomPad)) {
        item(key = "smart") { SmartLists(onOpen) }
        item(key = "title") { SectionTitle("Your playlists") }
        item(key = "new") {
            ListRow(title = "New playlist", subtitle = "", onClick = { creating = true }) {
                IconBlock(Icons.Rounded.Add)
            }
        }
        items(vm.playlists, key = { it.id }) { playlist ->
            val songs = remember(playlist, byId) { playlist.trackIds.mapNotNull { byId[it] } }
            ListRow(
                title = playlist.name,
                subtitle = if (songs.isEmpty()) "No songs yet" else countOf(songs.size, "song"),
                onClick = { onOpen(Overlay.Detail(DetailSource.Playlist(playlist.id))) },
                onMore = { menuFor = playlist }
            ) {
                Collage(remember(songs) { collageOf(songs) }, FrostIcons.QueueMusic)
            }
        }
    }

    if (creating) {
        NameDialog(
            title = "New playlist",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { creating = false },
            onConfirm = { name ->
                vm.createPlaylist(name)
                creating = false
            }
        )
    }
    PlaylistMenu(vm, menuFor, onClose = { menuFor = null })
}

/** The four lists Frost keeps by itself, in a block of two by two. */
@Composable
private fun SmartLists(onOpen: (Overlay) -> Unit) {
    BoxWithConstraints(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)) {
        // Room for the longest word beside its icon. Without it the words would break in half.
        val columns = if ((maxWidth - 8.dp) / 2 - 60.dp >= 72.dp * LocalDensity.current.fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmartList.entries.chunked(columns).forEach { line ->
                Row(
                    Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    line.forEach { list ->
                        SmartTile(list, Modifier.weight(1f).fillMaxHeight()) { onOpen(Overlay.Detail(list.source)) }
                    }
                }
            }
        }
    }
}

private enum class SmartList(val label: String, val source: DetailSource) {
    FAVORITES("Favorites", DetailSource.Favorites),
    RECENT("Recently played", DetailSource.Recent),
    MOST("Most played", DetailSource.MostPlayed),
    ADDED("Recently added", DetailSource.Added);

    val icon: ImageVector
        get() = when (this) {
            FAVORITES -> Icons.Rounded.Favorite
            RECENT -> FrostIcons.History
            MOST -> FrostIcons.MostPlayed
            ADDED -> FrostIcons.Added
        }
}

@Composable
private fun SmartTile(list: SmartList, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AccentTint)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            list.icon,
            contentDescription = null,
            tint = if (list == SmartList.FAVORITES) Heart else Ink,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(list.label, color = Ink, style = FrostType.button, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
