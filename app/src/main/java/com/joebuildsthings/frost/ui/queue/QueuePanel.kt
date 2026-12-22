package com.joebuildsthings.frost.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.DialogTitle
import com.joebuildsthings.frost.ui.EmptyNote
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.GhostButton
import com.joebuildsthings.frost.ui.countOf
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.PanelSurface
import kotlinx.coroutines.delay

private const val UNDO_MS = 6_000L

/** Long enough for the player to answer over its session, short enough that nobody trusts a wrong list. */
private const val ANSWER_MS = 900L

private class Undo(val text: String, val run: () -> Unit)

/** What the queue sheet shows, kept free of the view model. */
@Composable
internal fun QueuePanel(
    queue: () -> List<Track>,
    index: () -> Int,
    playing: Boolean,
    shuffle: Boolean,
    onTap: (Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onRemove: (Int) -> () -> Unit,
    onClear: () -> () -> Unit,
    onSave: () -> Unit,
    onShuffleOff: () -> Unit,
    modifier: Modifier = Modifier
) {
    val songs = queue()
    val now = index()
    val list = rememberLazyListState(initialFirstVisibleItemIndex = now.coerceAtLeast(0))
    val state = remember { QueueListState(songs, now, list) }
    LaunchedEffect(songs, now) { state.sync(songs, now) }
    // The list shows a change before the player confirms it. Should the player refuse, show the truth again.
    LaunchedEffect(state.sent) {
        if (state.sent == 0) return@LaunchedEffect
        delay(ANSWER_MS)
        state.sync(queue(), index())
    }

    var undo by remember { mutableStateOf<Undo?>(null) }
    val patience = LocalAccessibilityManager.current
        ?.calculateRecommendedTimeoutMillis(UNDO_MS, containsText = true, containsControls = true) ?: UNDO_MS
    LaunchedEffect(undo) {
        if (undo != null) {
            delay(patience)
            undo = null
        }
    }
    val calls = QueueCalls(
        refresh = { state.sync(queue(), index()) },
        onTap = onTap,
        onMove = onMove,
        onRemove = { at ->
            val title = queue().getOrNull(at)?.title.orEmpty()
            undo = Undo("Removed $title", onRemove(at))
        }
    )

    Column(modifier.fillMaxWidth()) {
        Heading(songs, now, shuffle, onShuffleOff)
        if (songs.isEmpty()) {
            Box(Modifier.weight(1f)) {
                EmptyNote(
                    title = "The queue is empty",
                    body = "Play a song, or choose Add to queue in its menu.",
                    icon = FrostIcons.QueueMusic
                )
                UndoBar(undo, { undo = null }, Modifier.align(Alignment.BottomCenter))
            }
        } else {
            Box(Modifier.weight(1f)) {
                QueueList(
                    state = state,
                    playing = playing,
                    arrangeable = !shuffle,
                    calls = calls,
                    modifier = Modifier.fillMaxSize(),
                    // Lets the last rows scroll clear of the undo bar.
                    bottomPad = PaddingValues(bottom = if (undo != null) 80.dp else 8.dp)
                )
                UndoBar(undo, { undo = null }, Modifier.align(Alignment.BottomCenter))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.1f)))
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
                BarAction("Save as playlist", FrostIcons.PlaylistAdd, onSave, Modifier.weight(1f))
                BarAction(
                    "Clear up next",
                    FrostIcons.PlaylistRemove,
                    onClick = { undo = Undo("Up next cleared", onClear()) },
                    modifier = Modifier.weight(1f),
                    enabled = if (shuffle) songs.size > 1 else now < songs.lastIndex
                )
            }
        }
    }
}

@Composable
private fun Heading(songs: List<Track>, now: Int, shuffle: Boolean, onShuffleOff: () -> Unit) {
    val summary = remember(songs, now, shuffle) {
        when {
            songs.isEmpty() -> ""
            shuffle -> "Shuffle is on, so these play in a mixed order. Turn it off to arrange them."
            now >= songs.lastIndex -> "Nothing up next"
            else -> {
                val rest = songs.subList(now + 1, songs.size)
                "${countOf(rest.size, "song")} up next, ${lengthLabel(rest.sumOf { it.durationMs })}"
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
        DialogTitle("Queue")
        if (summary.isNotEmpty()) {
            Text(summary, color = InkMuted, style = FrostType.detail, modifier = Modifier.padding(top = 2.dp))
        }
        if (shuffle && songs.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            GhostButton("Turn off shuffle", onShuffleOff, icon = FrostIcons.Shuffle)
        }
    }
}

/** Upside down colours, so it stands clear of the rows it floats over on every theme. */
@Composable
private fun UndoBar(undo: Undo?, onDone: () -> Unit, modifier: Modifier) {
    if (undo == null) return
    val paper = PanelSurface.copy(alpha = 1f)
    Row(
        modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .background(Ink, RoundedCornerShape(16.dp))
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            undo.text,
            color = paper,
            style = FrostType.detail,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        TextButton(
            onClick = {
                undo.run()
                onDone()
            },
            modifier = Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = paper)
        ) {
            Text("Undo", style = FrostType.button.copy(fontWeight = FontWeight.Bold))
        }
    }
}
