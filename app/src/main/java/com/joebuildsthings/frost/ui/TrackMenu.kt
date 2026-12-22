package com.joebuildsthings.frost.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.data.UNKNOWN_ARTIST
import com.joebuildsthings.frost.data.artistNames
import com.joebuildsthings.frost.ui.queue.PlaylistSheet
import com.joebuildsthings.frost.ui.queue.say
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Heart
import com.joebuildsthings.frost.ui.theme.InkMuted

private enum class MenuStep { Menu, Artists, Playlists, Edit }

/** Everything that can be done with one song. */
@Composable
fun TrackMenu(
    track: Track,
    vm: FrostViewModel,
    onDismiss: () -> Unit,
    playlistId: String? = null,
    /** Only the player offers these two, since they are about playing and not about the song. */
    onSleep: (() -> Unit)? = null,
    onSpeed: (() -> Unit)? = null
) {
    var step by remember { mutableStateOf(MenuStep.Menu) }
    // Set as soon as a line leads somewhere, so the sheet sliding away does not end the whole menu.
    var next by remember { mutableStateOf<MenuStep?>(null) }
    val artists = remember(track.artist, vm.artists) {
        artistTargets(track.artist) { vm.artistNamed(it)?.name }
    }

    when (step) {
        MenuStep.Edit -> EditInfoDialog(track, vm, onDismiss)
        MenuStep.Playlists -> PlaylistSheet(vm, listOf(track.id), onDismiss)
        MenuStep.Artists -> ArtistSheet(artists, onDismiss)
        MenuStep.Menu -> FrostSheet(onDismiss = { if (next == null) onDismiss() }) { close ->
            MenuLines(
                track = track,
                vm = vm,
                artists = artists,
                playlistId = playlistId,
                onSleep = onSleep,
                onSpeed = onSpeed,
                close = close,
                onStep = {
                    next = it
                    close { step = it }
                }
            )
        }
    }
}

@Composable
private fun MenuLines(
    track: Track,
    vm: FrostViewModel,
    artists: List<String>,
    playlistId: String?,
    onSleep: (() -> Unit)?,
    onSpeed: (() -> Unit)?,
    close: (() -> Unit) -> Unit,
    onStep: (MenuStep) -> Unit
) {
    val context = LocalContext.current
    val open = LocalOpen.current
    val favorite = track.id in vm.favorites
    val hasAlbum = track.albumId > 0L && remember(track.albumId, vm.albums) { vm.albums.any { it.id == track.albumId } }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(track.albumId, 320, Modifier.size(64.dp), iconSize = 28.dp, name = track.title)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            DialogTitle(track.title)
            if (track.artist.isNotEmpty()) {
                Text(
                    track.artist,
                    color = InkMuted,
                    style = FrostType.detail,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    if (onSleep != null) MenuItem("Sleep timer", FrostIcons.Timer) { close(onSleep) }
    if (onSpeed != null) MenuItem("Speed", FrostIcons.Speed) { close(onSpeed) }
    MenuItem("Play next", FrostIcons.PlayNext) {
        close {
            context.say(playNextLabel(1))
            vm.playNext(track)
        }
    }
    MenuItem("Add to queue", FrostIcons.QueueMusic) {
        close {
            vm.addToQueue(track)
            context.say("Added 1 song to the queue")
        }
    }
    // A song playing from outside the library has no id, so nothing can be kept or shared for it.
    if (track.id > 0L) {
        MenuItem("Add to playlist", FrostIcons.PlaylistAdd) { onStep(MenuStep.Playlists) }
        MenuItem(
            if (favorite) "Remove from favorites" else "Add to favorites",
            if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            tint = if (favorite) Heart else InkMuted
        ) { close { vm.toggleFavorite(track.id) } }
    }
    if (artists.isNotEmpty()) {
        MenuItem("Go to artist", Icons.Rounded.Person) {
            if (artists.size > 1) {
                onStep(MenuStep.Artists)
            } else {
                close { open(Overlay.Detail(DetailSource.Artist(artists.first()))) }
            }
        }
    }
    if (hasAlbum) {
        MenuItem("Go to album", FrostIcons.Album) {
            close { open(Overlay.Detail(DetailSource.Album(track.albumId))) }
        }
    }
    if (track.id > 0L) {
        MenuItem("Edit info", Icons.Rounded.Edit) { onStep(MenuStep.Edit) }
        MenuItem("Share", Icons.Rounded.Share) { close { shareTrack(context, track) } }
        if (playlistId != null) {
            MenuItem("Remove from this playlist", FrostIcons.PlaylistRemove) {
                close { vm.removeFromPlaylist(playlistId, track.id) }
            }
        }
    }
}

/** The artist pages a song leads to. [find] gives the name a page goes by, or null when there is none. */
internal fun artistTargets(raw: String, find: (String) -> String?): List<String> =
    artistNames(raw).filter { it != UNKNOWN_ARTIST }.mapNotNull(find).distinct()

/** Which of the artists on a song to open. */
@Composable
fun ArtistSheet(artists: List<String>, onDismiss: () -> Unit) {
    val open = LocalOpen.current
    FrostSheet(onDismiss) { close ->
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) { DialogTitle("Go to artist") }
        artists.forEach { name ->
            MenuItem(name, Icons.Rounded.Person) { close { open(Overlay.Detail(DetailSource.Artist(name))) } }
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
    var title by remember { mutableStateOf(fieldOf(track.title)) }
    var artist by remember { mutableStateOf(fieldOf(track.artist)) }
    var album by remember { mutableStateOf(fieldOf(track.album)) }
    val save = {
        vm.editTrack(
            track.id,
            title.text.ifBlank { original.title },
            artist.text.ifBlank { original.artist },
            album.text.ifBlank { original.album }
        )
        onDone()
    }
    GlassDialog(onDismiss = onDone) {
        DialogTitle("Edit info")
        Text("Only changes how Frost shows it. The file stays as it is.", color = InkMuted, style = FrostType.detail)
        Spacer(Modifier.height(16.dp))
        FrostField("Title", title, { title = it }, onDone = null)
        Spacer(Modifier.height(8.dp))
        FrostField("Artist", artist, { artist = it }, onDone = null)
        Spacer(Modifier.height(8.dp))
        FrostField("Album", album, { album = it }, onDone = save)
        if (track.id in vm.edits) {
            Spacer(Modifier.height(12.dp))
            GhostButton("Restore file info", {
                vm.resetTrack(track.id)
                onDone()
            }, Modifier.fillMaxWidth(), Icons.Rounded.Refresh)
        }
        Spacer(Modifier.height(20.dp))
        DialogButtons("Save", onDone, save)
    }
}

/**
 * Hands one song to another app. The address is built from the numeric id alone and never from the
 * song's own text, and the read permission covers just that address.
 */
fun shareTrack(context: Context, track: Track) {
    if (track.id <= 0L) return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "audio/*"
        putExtra(Intent.EXTRA_STREAM, track.uri)
        clipData = ClipData.newRawUri(null, track.uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, null))
}
