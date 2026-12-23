package com.joebuildsthings.frost.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.ui.queue.PlayerQueue
import com.joebuildsthings.frost.ui.queue.QueuePanel
import com.joebuildsthings.frost.ui.queue.say

/** Everything waiting to play: arrange it, jump around in it, clear it or keep it as a playlist. */
@Composable
fun QueueSheet(vm: FrostViewModel, onDismiss: () -> Unit) {
    val player = remember(vm) { PlayerQueue(vm) }
    val songs by remember(player) { derivedStateOf { player.songs() } }
    val context = LocalContext.current
    var naming by remember { mutableStateOf(false) }

    FrostSheet(onDismiss, scrolls = false) {
        QueuePanel(
            // Read as functions, so a changed queue only redraws the list and not the sheet around it.
            queue = { songs },
            index = player::index,
            playing = vm.playWhenReady,
            onTap = player::tap,
            onMove = player::move,
            onRemove = player::remove,
            onClear = player::clearUpNext,
            onSave = { naming = true },
            cut = player.cut,
            modifier = Modifier.fillMaxHeight(0.94f)
        )
    }
    if (naming) {
        NameDialog(
            title = "Save as playlist",
            initial = "",
            confirmLabel = "Save",
            onDismiss = { naming = false },
            onConfirm = { name ->
                naming = false
                context.say("${countOf(player.saveAs(name), "song")} saved to ${name.trim().ifEmpty { "New playlist" }}")
            }
        )
    }
}
