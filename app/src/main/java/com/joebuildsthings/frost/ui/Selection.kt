package com.joebuildsthings.frost.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track

/** Songs being picked. Starts with a long press on a row and covers one list at a time. */
@Stable
class Selection {
    var ids by mutableStateOf<Set<Long>>(emptySet())
        private set

    /** The playlist these songs are shown in, which allows removing them from it. */
    var playlistId by mutableStateOf<String?>(null)
        private set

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
}

/** One for the whole app, so the shell can swap the bars while songs are being picked. */
val LocalSelection = staticCompositionLocalOf { Selection() }

/** Replaces the mini player and tabs while songs are being picked. */
@Composable
fun SelectionBar(vm: FrostViewModel, selection: Selection, modifier: Modifier = Modifier) {
}
