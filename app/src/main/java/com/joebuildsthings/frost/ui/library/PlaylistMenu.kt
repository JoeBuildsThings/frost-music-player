package com.joebuildsthings.frost.ui.library

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.ui.DialogTitle
import com.joebuildsthings.frost.ui.FrostSheet
import com.joebuildsthings.frost.ui.GhostButton
import com.joebuildsthings.frost.ui.GlassDialog
import com.joebuildsthings.frost.ui.MenuItem
import com.joebuildsthings.frost.ui.NameDialog
import com.joebuildsthings.frost.ui.PrimaryButton
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.InkMuted

/**
 * What can be done to a playlist, in the list and on its own page. Keep it in the composition
 * while [playlist] is null: the file picker answers after the menu has closed.
 */
@Composable
internal fun PlaylistMenu(vm: FrostViewModel, playlist: Playlist?, onClose: () -> Unit, onDeleted: () -> Unit = {}) {
    var renaming by remember { mutableStateOf<Playlist?>(null) }
    var deleting by remember { mutableStateOf<Playlist?>(null) }
    var exporting by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        val id = exporting
        exporting = null
        if (uri != null && id != null) {
            vm.exportPlaylist(id, uri) { ok ->
                Toast.makeText(context, if (ok) "Playlist saved" else "Could not save the playlist", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (playlist != null) {
        FrostSheet(onClose) { close ->
            Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { DialogTitle(playlist.name) }
            MenuItem("Rename", Icons.Rounded.Edit) { close { renaming = playlist } }
            MenuItem("Save as M3U file", Icons.Rounded.Share) {
                close {
                    exporting = playlist.id
                    exporter.launch(fileNameFor(playlist.name))
                }
            }
            MenuItem("Delete playlist", Icons.Rounded.Delete) { close { deleting = playlist } }
        }
    }

    renaming?.let { target ->
        NameDialog(
            title = "Rename playlist",
            initial = target.name,
            confirmLabel = "Save",
            onDismiss = { renaming = null },
            onConfirm = { name ->
                vm.renamePlaylist(target.id, name)
                renaming = null
            }
        )
    }

    deleting?.let { target ->
        GlassDialog(onDismiss = { deleting = null }) {
            DialogTitle("Delete ${target.name}?")
            Spacer(Modifier.height(8.dp))
            Text("The playlist goes away for good. Its songs stay on your phone.", color = InkMuted, style = FrostType.body)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Cancel", { deleting = null }, Modifier.weight(1f))
                PrimaryButton("Delete", {
                    deleting = null
                    vm.deletePlaylist(target.id)
                    onDeleted()
                }, Modifier.weight(1f))
            }
        }
    }
}

private fun fileNameFor(name: String): String =
    name.replace(Regex("""[\\/:*?"<>|]"""), " ").trim().ifEmpty { "Playlist" } + ".m3u8"
