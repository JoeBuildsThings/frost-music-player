package com.joebuildsthings.frost.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.queue.BarAction
import com.joebuildsthings.frost.ui.queue.PlaylistSheet
import com.joebuildsthings.frost.ui.queue.say
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Heart
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.PanelSurface
import com.joebuildsthings.frost.ui.theme.barHazeStyle
import com.joebuildsthings.frost.ui.theme.glassEdge
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

/** Songs being picked. Starts with a long press on a row and covers one list at a time. */
@Stable
class Selection {
    var ids by mutableStateOf<Set<Long>>(emptySet())
        private set

    /** The playlist these songs are shown in, which allows removing them from it. */
    var playlistId by mutableStateOf<String?>(null)
        private set

    /** The songs on the page in front, in the order it shows them. Empty when the page has not said. */
    var page by mutableStateOf<List<Track>>(emptyList())
        private set
    private var pageOwner: Any? = null

    val active: Boolean get() = ids.isNotEmpty()

    fun start(id: Long, playlistId: String? = null) {
        this.playlistId = playlistId
        ids = setOf(id)
    }

    fun toggle(id: Long) {
        ids = if (id in ids) ids - id else ids + id
    }

    fun selectAll(tracks: List<Track>) {
        ids = tracks.mapTo(HashSet()) { it.id }
    }

    fun clear() {
        ids = emptySet()
        playlistId = null
    }

    internal fun show(owner: Any, tracks: List<Track>) {
        pageOwner = owner
        page = tracks
    }

    /** During a page change the next page shows up before the last one leaves, so only the owner may clear. */
    internal fun hide(owner: Any) {
        if (pageOwner !== owner) return
        pageOwner = null
        page = emptyList()
    }
}

/** One for the whole app, so the shell can swap the bars while songs are being picked. */
val LocalSelection = staticCompositionLocalOf { Selection() }

/**
 * A page with songs calls this with [tracks] as it lists them. "Select all" takes them from here, and
 * picked songs are played and queued in this order.
 */
@Composable
fun SelectableSongs(tracks: List<Track>) {
    val selection = LocalSelection.current
    val owner = remember { Any() }
    LaunchedEffect(selection, tracks) { selection.show(owner, tracks) }
    DisposableEffect(selection) { onDispose { selection.hide(owner) } }
}

/**
 * The picked songs in the order of the [page], then any it no longer lists in the order of the [library].
 * Songs that have left the library are dropped.
 */
internal fun pickedInOrder(ids: Set<Long>, page: List<Track>, library: List<Track>): List<Track> {
    if (ids.isEmpty()) return emptyList()
    val known = HashMap<Long, Track>()
    library.forEach { if (it.id in ids) known[it.id] = it }
    val picked = LinkedHashMap<Long, Track>()
    page.forEach { shown -> known[shown.id]?.let { picked[it.id] = it } }
    known.values.takeIf { it.size > picked.size }?.let {
        library.forEach { track -> if (track.id in ids) picked.getOrPut(track.id) { track } }
    }
    return picked.values.toList()
}

private class PickAction(
    val label: String,
    val icon: ImageVector,
    val tint: Color? = null,
    val description: String? = null,
    val run: () -> Unit
)

/** Replaces the mini player and tabs while songs are being picked. Blurs what [hazeState] captures, if given. */
@Composable
fun SelectionBar(
    vm: FrostViewModel,
    selection: Selection,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val context = LocalContext.current
    val picked = remember(selection.ids, selection.page, vm.tracks) {
        pickedInOrder(selection.ids, selection.page, vm.tracks)
    }
    // Everything picked can vanish at once, when a rescan finds the files gone.
    LaunchedEffect(picked.isEmpty(), selection.active) {
        if (picked.isEmpty() && selection.active && vm.scanned) selection.clear()
    }
    var choosing by remember { mutableStateOf(false) }
    val count = countOf(picked.size, "song")
    val ids = remember(picked) { picked.mapTo(HashSet()) { it.id } }
    val allFavorite = remember(ids, vm.favorites) { ids.isNotEmpty() && vm.favorites.containsAll(ids) }
    fun finish(message: String) {
        context.say(message)
        selection.clear()
    }

    val actions = buildList {
        add(PickAction("Play", FrostIcons.Play) {
            vm.play(picked, 0)
            finish("Playing $count")
        })
        add(PickAction("Play next", FrostIcons.PlayNext) {
            finish(playNextLabel(vm, picked.size))
            vm.playNext(picked)
        })
        add(PickAction("Add to queue", FrostIcons.QueueMusic) {
            vm.addToQueue(picked)
            finish("Added $count to the queue")
        })
        add(PickAction("Add to playlist", FrostIcons.PlaylistAdd) { choosing = true })
        add(PickAction(
            "Favorite",
            if (allFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            tint = Heart,
            description = if (allFavorite) "Remove from favorites" else "Add to favorites"
        ) {
            vm.setFavorite(ids, !allFavorite)
            finish(if (allFavorite) "Removed $count from favorites" else "Added $count to favorites")
        })
        val from = selection.playlistId?.let { id -> vm.playlists.firstOrNull { it.id == id } }
        if (from != null) {
            add(PickAction("Remove", FrostIcons.PlaylistRemove, description = "Remove from ${from.name}") {
                vm.removeFromPlaylist(from.id, ids)
                finish("Removed $count from ${from.name}")
            })
        }
    }

    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (hazeState != null) {
                    Modifier.hazeEffect(state = hazeState, style = barHazeStyle())
                } else {
                    Modifier.background(PanelSurface)
                }
            )
            .glassEdge(shape)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        val cell = 58.dp * LocalDensity.current.fontScale
        val oneLine = maxWidth > cell * actions.size + 320.dp * LocalDensity.current.fontScale
        val columns = if (maxWidth / actions.size >= cell) actions.size else (actions.size + 1) / 2
        val head = @Composable { place: Modifier ->
            PickHead(
                count = picked.size,
                all = selection.page.isNotEmpty() && selection.page.all { it.id in selection.ids },
                canSelectAll = selection.page.isNotEmpty(),
                onClose = selection::clear,
                onAll = { selection.selectAll(selection.page) },
                modifier = place
            )
        }
        if (oneLine) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                head(Modifier.weight(1f))
                actions.forEach { PickCell(it, Modifier.padding(horizontal = 4.dp).weight(0.28f)) }
            }
        } else {
            Column {
                head(Modifier.fillMaxWidth())
                actions.chunked(columns).forEach { line ->
                    Row {
                        line.forEach { PickCell(it, Modifier.weight(1f)) }
                        repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    if (choosing) {
        PlaylistSheet(
            vm = vm,
            ids = picked.map { it.id },
            onDismiss = { choosing = false },
            onDone = {
                choosing = false
                selection.clear()
            }
        )
    }
}

/** With shuffle on the player places added songs at random, so promising "next" would be untrue. */
internal fun playNextLabel(vm: FrostViewModel, n: Int): String = when {
    vm.shuffle && vm.queue.isNotEmpty() -> "Added ${countOf(n, "song")} to the shuffled queue"
    n == 1 -> "Playing next"
    else -> "Playing ${countOf(n, "song")} next"
}

@Composable
private fun PickHead(
    count: Int,
    all: Boolean,
    canSelectAll: Boolean,
    onClose: () -> Unit,
    onAll: () -> Unit,
    modifier: Modifier
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconAction(Icons.Rounded.Close, "Stop selecting", onClose)
        Text(
            "$count selected",
            color = Ink,
            style = FrostType.section,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        if (canSelectAll) {
            TextButton(
                onClick = onAll,
                enabled = !all,
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = Ink, disabledContentColor = Ink.copy(alpha = 0.38f))
            ) {
                Text("Select all", style = FrostType.button, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PickCell(action: PickAction, modifier: Modifier) {
    Box(modifier) {
        BarAction(
            action.label,
            action.icon,
            action.run,
            Modifier.fillMaxWidth(),
            tint = action.tint ?: Ink,
            description = action.description
        )
    }
}
