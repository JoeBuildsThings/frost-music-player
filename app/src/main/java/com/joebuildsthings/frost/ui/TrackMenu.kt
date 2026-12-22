package com.joebuildsthings.frost.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.glassFlat

@Composable
fun TrackMenu(track: Track, vm: FrostViewModel, onDismiss: () -> Unit, playlistId: String? = null) {
    var picking by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val favorite = track.id in vm.favorites
    val context = LocalContext.current

    if (editing) {
        EditInfoDialog(track, vm, onDone = {
            editing = false
            onDismiss()
        })
    } else if (naming) {
        NameDialog(
            title = "New playlist",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { naming = false },
            onConfirm = { name ->
                vm.createPlaylist(name, track.id)
                naming = false
                onDismiss()
            }
        )
    } else if (picking) {
        GlassDialog(onDismiss = { picking = false }) {
            DialogTitle("Add to playlist")
            Spacer(Modifier.height(8.dp))
            MenuItem("New playlist", Icons.Rounded.Add) { naming = true }
            Column(
                Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                vm.playlists.forEach { p ->
                    MenuItem(p.name, FrostIcons.QueueMusic) {
                        vm.addToPlaylist(p.id, track.id)
                        onDismiss()
                    }
                }
            }
        }
    } else {
        GlassDialog(onDismiss = onDismiss) {
            DialogTitle(track.title)
            Text(track.artist, color = InkMuted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            MenuItem("Play next", FrostIcons.Play) {
                vm.playNext(track)
                onDismiss()
            }
            MenuItem("Add to queue", FrostIcons.QueueMusic) {
                vm.addToQueue(track)
                onDismiss()
            }
            MenuItem(
                if (favorite) "Remove from favorites" else "Add to favorites",
                if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder
            ) {
                vm.toggleFavorite(track.id)
                onDismiss()
            }
            MenuItem("Add to playlist", Icons.Rounded.Add) { picking = true }
            MenuItem("Edit info", Icons.Rounded.Edit) { editing = true }
            MenuItem("Share", Icons.Rounded.Share) {
                shareTrack(context, track)
                onDismiss()
            }
            if (playlistId != null) {
                MenuItem("Remove from this playlist", Icons.Rounded.Delete) {
                    vm.removeFromPlaylist(playlistId, track.id)
                    onDismiss()
                }
            }
        }
    }
}

/**
 * Corrects a song's title, artist and album inside Frost. The audio file is left untouched,
 * so nothing can be damaged and no storage prompt is needed.
 */
@Composable
fun EditInfoDialog(track: Track, vm: FrostViewModel, onDone: () -> Unit) {
    val original = vm.originalOf(track.id) ?: track
    var title by remember { mutableStateOf(track.title) }
    var artist by remember { mutableStateOf(track.artist) }
    var album by remember { mutableStateOf(track.album) }
    val edited = track.id in vm.edits
    GlassDialog(onDismiss = onDone) {
        DialogTitle("Edit info")
        Spacer(Modifier.height(12.dp))
        InfoField("Title", title) { title = it }
        Spacer(Modifier.height(10.dp))
        InfoField("Artist", artist) { artist = it }
        Spacer(Modifier.height(10.dp))
        InfoField("Album", album) { album = it }
        if (edited) {
            Spacer(Modifier.height(6.dp))
            MenuItem("Restore file info", Icons.Rounded.Refresh) {
                vm.resetTrack(track.id)
                onDone()
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Cancel", onDone, Modifier.weight(1f))
            PrimaryButton("Save", {
                vm.editTrack(
                    track.id,
                    title.ifBlank { original.title },
                    artist.ifBlank { original.artist },
                    album.ifBlank { original.album }
                )
                onDone()
            }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun InfoField(label: String, value: String, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = InkMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .glassFlat(RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = { if (it.length <= 200) onChange(it.replace('\n', ' ')) },
                singleLine = true,
                textStyle = TextStyle(color = Ink, fontSize = 16.sp),
                cursorBrush = SolidColor(Accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label }
            )
        }
    }
}

fun shareTrack(context: Context, track: Track) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "audio/*"
        putExtra(Intent.EXTRA_STREAM, track.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null))
}
