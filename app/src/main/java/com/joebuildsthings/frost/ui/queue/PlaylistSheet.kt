package com.joebuildsthings.frost.ui.queue

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.ui.DialogTitle
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.FrostSheet
import com.joebuildsthings.frost.ui.IconBlock
import com.joebuildsthings.frost.ui.ListRow
import com.joebuildsthings.frost.ui.NameDialog
import com.joebuildsthings.frost.ui.countOf

/** Says what happened to [asked] songs of which [added] were new to the playlist. */
internal fun addedLabel(asked: Int, added: Int, playlist: String): String = when {
    added == 0 -> "Already in $playlist"
    added == asked -> "Added ${countOf(added, "song")} to $playlist"
    else -> "Added ${countOf(added, "song")} to $playlist, ${asked - added} already there"
}

/** Puts songs in a playlist, old or new. [onDone] runs once they are in, [onDismiss] when nothing was chosen. */
@Composable
internal fun PlaylistSheet(vm: FrostViewModel, ids: List<Long>, onDismiss: () -> Unit, onDone: () -> Unit = onDismiss) {
    var naming by remember { mutableStateOf(false) }
    // Decided before the sheet slides away, so its going is not mistaken for giving up.
    var chosen by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (naming) {
        NameDialog(
            title = "New playlist",
            initial = "",
            confirmLabel = "Create",
            onDismiss = onDismiss,
            onConfirm = { name ->
                vm.addToPlaylist(vm.createPlaylist(name), ids)
                context.say(addedLabel(ids.size, ids.size, name.trim().ifEmpty { "New playlist" }))
                onDone()
            }
        )
        return
    }
    FrostSheet(onDismiss = { if (!chosen) onDismiss() }, scrolls = false) { close ->
        Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) { DialogTitle("Add to playlist") }
        LazyColumn {
            item(key = "new") {
                ListRow("New playlist", "", onClick = {
                    chosen = true
                    close { naming = true }
                }) { IconBlock(Icons.Rounded.Add) }
            }
            items(vm.playlists, key = { it.id }) { playlist ->
                ListRow(playlist.name, countOf(playlist.trackIds.size, "song"), onClick = {
                    chosen = true
                    close {
                        context.say(addedLabel(ids.size, newTo(playlist, ids), playlist.name))
                        vm.addToPlaylist(playlist.id, ids)
                        onDone()
                    }
                }) { IconBlock(FrostIcons.QueueMusic) }
            }
        }
    }
}

private fun newTo(playlist: Playlist, ids: List<Long>): Int {
    val there = playlist.trackIds.toHashSet()
    return ids.count { it !in there }
}
