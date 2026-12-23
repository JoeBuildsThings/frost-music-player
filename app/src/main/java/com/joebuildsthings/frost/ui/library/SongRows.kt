package com.joebuildsthings.frost.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.IconAction
import com.joebuildsthings.frost.ui.LocalSelection
import com.joebuildsthings.frost.ui.NumberedRow
import com.joebuildsthings.frost.ui.PlayButton
import com.joebuildsthings.frost.ui.TrackRow

/** A song in any library list: a tap plays, a long press starts picking, and while picking taps toggle. */
@Composable
internal fun SongRow(
    track: Track,
    vm: FrostViewModel,
    onPlay: () -> Unit,
    onMore: () -> Unit,
    playlistId: String? = null,
    /** Set on albums, where the cover would be the same on every row. */
    number: Int? = null,
    detail: String = track.artist
) {
    val selection = LocalSelection.current
    val picking = selection.active
    val current = track.id == vm.current?.id
    val playing = current && vm.playWhenReady
    val favorite = track.id in vm.favorites
    val picked = if (picking) track.id in selection.ids else null
    val onClick = { if (selection.active) selection.toggle(track.id) else onPlay() }
    val onLongClick = { if (selection.active) selection.toggle(track.id) else selection.start(track.id, playlistId) }
    if (number == null) {
        TrackRow(track, current, favorite, onClick, onMore, playing, picked, onLongClick)
    } else {
        NumberedRow(track, number, detail, current, favorite, onClick, onMore, playing, picked, onLongClick)
    }
}

/** The one row of controls above a list. [leading] takes what room is left beside shuffle and play. */
@Composable
internal fun PlayControls(
    tracks: List<Track>,
    vm: FrostViewModel,
    modifier: Modifier = Modifier,
    leading: @Composable RowScope.() -> Unit
) {
    val picking = LocalSelection.current.active
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Spacer(Modifier.width(8.dp))
        IconAction(FrostIcons.Shuffle, "Shuffle", { vm.shuffleAll(tracks) }, enabled = !picking)
        Spacer(Modifier.width(8.dp))
        PlayButton(false, { vm.play(tracks, 0) }, 48.dp, enabled = !picking, description = "Play all")
    }
}
