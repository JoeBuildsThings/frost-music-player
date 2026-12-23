package com.joebuildsthings.frost.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.Art
import com.joebuildsthings.frost.ui.BrowseBy
import com.joebuildsthings.frost.ui.DetailSource
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.IconBlock
import com.joebuildsthings.frost.ui.ListRow
import com.joebuildsthings.frost.ui.LocalSelection
import com.joebuildsthings.frost.ui.Overlay
import com.joebuildsthings.frost.ui.PlayButton
import com.joebuildsthings.frost.ui.PrimaryButton
import com.joebuildsthings.frost.ui.SelectableSongs
import com.joebuildsthings.frost.ui.TrackMenu
import com.joebuildsthings.frost.ui.countOf
import com.joebuildsthings.frost.ui.formatDuration
import com.joebuildsthings.frost.ui.library.Collage
import com.joebuildsthings.frost.ui.library.SongRow
import com.joebuildsthings.frost.ui.library.Tab
import com.joebuildsthings.frost.ui.library.collageOf
import com.joebuildsthings.frost.ui.player.rememberPlayhead
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.AccentTint
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Heart
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted

private const val ROWS = 3
private const val TILES = 12
private const val SHELF = 20
private val Edge = PaddingValues(horizontal = 20.dp)

/**
 * The song you left on, one tap from playing, then what you played, love and added lately. The first
 * item is the shelf: for as long as it can be seen, the app leaves the mini player out.
 */
@Composable
internal fun HomePage(
    vm: FrostViewModel,
    state: LazyListState,
    bottomPad: Dp,
    topPad: Dp,
    onTab: (Tab) -> Unit,
    onBrowse: (BrowseBy) -> Unit,
    onOpen: (Overlay) -> Unit
) {
    val library = vm.tracks
    if (library.isEmpty()) {
        NoSongs(vm, topPad, bottomPad, onOpen)
        return
    }
    val current = vm.current
    val lists = remember(library, vm.recent, vm.plays, current?.id) { homeLists(library, vm.recent, vm.plays, current?.id) }
    val byId = remember(library) { library.associateBy { it.id } }
    val favorites = remember(byId, vm.favorites) { vm.favorites.mapNotNull { byId[it] } }
    val untouched = lists.recent.isEmpty() && vm.playlists.isEmpty()
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    val more: (Track) -> Unit = { menuTrack = it }
    val rows = (if (untouched && current == null) lists.added else lists.recent).take(ROWS)
    SelectableSongs(rows)

    LazyColumn(state = state, contentPadding = PaddingValues(top = topPad, bottom = bottomPad)) {
        item(key = "shelf") {
            when {
                current != null -> Shelf(vm, current, more, onOpen)
                vm.restoring -> ShelfPlaceholder()
                else -> FirstShelf(vm, library, lists.recent.isEmpty(), more)
            }
        }
        if (current != null) item(key = "start") { QuickStarts(vm, library, favorites) }
        if (lists.recent.isNotEmpty()) {
            section("Recently played") { onOpen(Overlay.Detail(DetailSource.Recent)) }
            itemsIndexed(rows, key = { _, t -> "r:${t.id}" }) { i, track ->
                SongRow(track, vm, onPlay = { vm.play(lists.recent, i) }, onMore = { more(track) })
            }
        }
        if (lists.most.isNotEmpty()) {
            section("Most played") { onOpen(Overlay.Detail(DetailSource.MostPlayed)) }
            item(key = "most") { MostPlayed(vm, lists.most, more) }
        }
        section("Recently added") { onOpen(Overlay.Detail(DetailSource.Added)) }
        if (untouched && current == null) {
            itemsIndexed(rows, key = { _, t -> "n:${t.id}" }) { i, track ->
                SongRow(track, vm, onPlay = { vm.play(lists.added, i) }, onMore = { more(track) })
            }
        } else {
            item(key = "added") {
                LazyRow(contentPadding = Edge, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(lists.added.take(TILES), key = { _, t -> t.id }) { i, track ->
                        SongTile(track, 132.dp, { more(track) }) { vm.play(lists.added, i) }
                    }
                }
            }
        }
        if (vm.playlists.isNotEmpty()) {
            section("Playlists") { onTab(Tab.PLAYLISTS) }
            items(vm.playlists.take(PLAYLISTS).chunked(2), key = { "p:" + it.first().id }) { pair ->
                PlaylistPair(pair, byId, onOpen)
            }
        }
        if (untouched && vm.folders.isNotEmpty()) {
            section("Folders") {
                onBrowse(BrowseBy.FOLDERS)
                onTab(Tab.BROWSE)
            }
            items(vm.folders.take(ROWS), key = { "f:" + it.path }) { folder ->
                ListRow(folder.name, countOf(folder.tracks.size, "song"), { onOpen(Overlay.Detail(DetailSource.Folder(folder.path))) }) {
                    IconBlock(FrostIcons.Folder)
                }
            }
        }
    }
    menuTrack?.let { TrackMenu(it, vm, onDismiss = { menuTrack = null }) }
}

private const val PLAYLISTS = 6

/** A section name. The whole line opens the full list. */
private fun LazyListScope.section(name: String, onOpen: () -> Unit) {
    item(key = "s:$name") {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .clickable(onClickLabel = "Show all", role = Role.Button, onClick = onOpen)
                .heightIn(min = 48.dp)
                .padding(start = 20.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                name,
                color = Ink,
                style = FrostType.section,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
            Icon(FrostIcons.ChevronRight, contentDescription = null, tint = InkMuted, modifier = Modifier.size(24.dp))
        }
    }
}

// ---------- the shelf ----------

/** Big enough to be the first thing seen, small enough that the next cover shows on any phone. */
private fun shelfSide(width: Dp): Dp = minOf(232.dp, width * 0.585f)

/** Lets a next cover and its two lines of text end level with the big one. */
private val Step = 49.dp

/** On a phone lying on its side the words stand beside the covers, or nothing else would fit. */
@Composable
private fun ShelfFrame(covers: @Composable (Dp) -> Unit, words: @Composable () -> Unit) {
    val short = LocalConfiguration.current.screenHeightDp < 480
    BoxWithConstraints(Modifier.padding(top = 8.dp)) {
        if (short && maxWidth >= 560.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { covers(172.dp) }
                Box(Modifier.weight(1f)) { words() }
            }
        } else {
            val side = shelfSide(maxWidth)
            Column {
                covers(side)
                Spacer(Modifier.height(16.dp))
                words()
            }
        }
    }
}

/** What was playing, whole and large, with the songs that really come next standing after it. */
@Composable
private fun Shelf(vm: FrostViewModel, track: Track, onMore: (Track) -> Unit, onOpen: (Overlay) -> Unit) {
    val queue = vm.queue
    val order = vm.playOrder
    val next = remember(queue, order) { order.take(SHELF).filter { it in queue.indices } }
    val row = rememberLazyListState()
    LaunchedEffect(vm.queueIndex, track.id) { row.scrollToItem(0) }
    ShelfFrame(
        covers = { side ->
            LazyRow(state = row, contentPadding = Edge, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                item(key = "now") {
                    CoverTile(track, side, 20.dp, "Open player", { onMore(track) }) { onOpen(Overlay.NowPlaying) }
                }
                items(next, key = { it }) { i -> SongTile(queue[i], side - Step, { onMore(queue[i]) }) { vm.jumpTo(i) } }
            }
        }
    ) {
        val head = rememberPlayhead(vm, everyMs = 500L)
        // Text changes once a second at most, however often the line below moves.
        val left by remember(head) {
            derivedStateOf { if (head.duration > 0L) formatDuration(head.duration - head.position) + " left" else "" }
        }
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(end = 16.dp)
            ) {
                Text(track.title, color = Ink, style = FrostType.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row {
                    if (track.artist.isNotBlank()) {
                        Text(
                            track.artist,
                            color = InkMuted,
                            style = FrostType.body,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (left.isNotEmpty()) Text(", ", color = InkMuted, style = FrostType.body, maxLines = 1)
                    }
                    // The time never gives way to a long name.
                    Text(left, color = InkMuted, style = FrostType.body, maxLines = 1)
                }
                Spacer(Modifier.height(12.dp))
                PlayedLine({ head.fraction }, Modifier.fillMaxWidth())
            }
            PlayButton(vm.playWhenReady, { vm.togglePlay() }, 64.dp)
        }
    }
}

@Composable
private fun PlayedLine(fraction: () -> Float, modifier: Modifier) {
    val rest = Ink.copy(alpha = 0.14f)
    val played = Accent
    Box(
        modifier
            .height(4.dp)
            .drawBehind {
                val y = size.height / 2
                val length = size.width - size.height
                drawLine(rest, Offset(y, y), Offset(y + length, y), size.height, StrokeCap.Round)
                val at = length * fraction()
                if (at > 0f) drawLine(played, Offset(y, y), Offset(y + at, y), size.height, StrokeCap.Round)
            }
    )
}

/** Holds the shelf's place for the moment it takes to find out where the last song stopped. */
@Composable
private fun ShelfPlaceholder() {
    val tint = AccentTint
    @Composable
    fun block(modifier: Modifier, corner: Dp) = Box(modifier.background(tint, RoundedCornerShape(corner)))
    ShelfFrame(
        covers = { side ->
            LazyRow(contentPadding = Edge, horizontalArrangement = Arrangement.spacedBy(16.dp), userScrollEnabled = false) {
                item { block(Modifier.size(side), 20.dp) }
                item { block(Modifier.size(side - Step), 12.dp) }
            }
        }
    ) {
        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .heightIn(min = 72.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            block(Modifier.size(160.dp, 24.dp), 8.dp)
            block(Modifier.size(112.dp, 16.dp), 8.dp)
        }
    }
}

/** No song to go back to, so the shelf holds one cover from each of the fullest albums. */
@Composable
private fun FirstShelf(vm: FrostViewModel, library: List<Track>, new: Boolean, onMore: (Track) -> Unit) {
    val covers = remember(library) { firstCovers(library) }
    val words: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("${countOf(library.size, "song")} ready", color = Ink, style = FrostType.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (new) Text("Home remembers what you play.", color = InkMuted, style = FrostType.body)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Shuffle all", { vm.shuffleAll(library) }, Modifier.fillMaxWidth(), FrostIcons.Shuffle)
        }
    }
    if (covers.isEmpty()) {
        Box(Modifier.padding(top = 8.dp)) { words() }
        return
    }
    ShelfFrame(
        covers = { side ->
            LazyRow(contentPadding = Edge, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                itemsIndexed(covers, key = { _, t -> t.id }) { i, track ->
                    if (i == 0) {
                        CoverTile(track, side, 20.dp, "Play", { onMore(track) }) { vm.play(covers, 0) }
                    } else {
                        SongTile(track, side - Step, { onMore(track) }) { vm.play(covers, i) }
                    }
                }
            }
        },
        words = words
    )
}

// ---------- the rest ----------

/** Ways to start something else without choosing a song. */
@Composable
private fun QuickStarts(vm: FrostViewModel, library: List<Track>, favorites: List<Track>) {
    val picks = buildList<@Composable (Modifier) -> Unit> {
        add { QuickStart("Shuffle all", FrostIcons.Shuffle, Ink, it) { vm.shuffleAll(library) } }
        if (favorites.isNotEmpty()) add { QuickStart("Play favorites", FrostIcons.Favorite, Heart, it) { vm.play(favorites, 0) } }
    }
    BoxWithConstraints(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
        // Room for the longest word beside its icon, or they stand one above the other.
        val columns = if ((maxWidth - 8.dp) / 2 - 60.dp >= 72.dp * LocalDensity.current.fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            picks.chunked(columns).forEach { line ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { pick ->
                        pick(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStart(label: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AccentTint)
            .clickable(enabled = !LocalSelection.current.active, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = Ink, style = FrostType.button, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A lone cover. Its name is only spoken, so the place it is used in has to make clear what it is. */
@Composable
private fun CoverTile(track: Track, side: Dp, corner: Dp, action: String, onMore: () -> Unit, onClick: () -> Unit) {
    Art(
        track.albumId,
        if (side > 64.dp) 512 else 128,
        Modifier
            .size(side)
            .clip(RoundedCornerShape(corner))
            .combinedClickable(
                enabled = !LocalSelection.current.active,
                onClickLabel = action,
                role = Role.Button,
                onLongClickLabel = "More options",
                onLongClick = onMore,
                onClick = onClick
            )
            .semantics { contentDescription = track.title },
        corner,
        side / 3,
        track.title
    )
}

/** A cover with its song below, pressed as one. */
@Composable
private fun SongTile(track: Track, side: Dp, onMore: () -> Unit, onClick: () -> Unit) {
    Column(
        Modifier
            .width(side)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                enabled = !LocalSelection.current.active,
                onClickLabel = "Play",
                role = Role.Button,
                onLongClickLabel = "More options",
                onLongClick = onMore,
                onClick = onClick
            )
    ) {
        Art(track.albumId, 512, Modifier.size(side), 12.dp, side / 3, track.title)
        Spacer(Modifier.height(8.dp))
        Caption(track.title, track.artist)
    }
}

@Composable
private fun Caption(title: String, detail: String) {
    Text(title, color = Ink, style = FrostType.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(detail, color = InkMuted, style = FrostType.detail, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** The song played most, and the four behind it at half its size. */
@Composable
private fun MostPlayed(vm: FrostViewModel, most: List<Track>, onMore: (Track) -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        val gap = 12.dp
        val small = (minOf(maxWidth, 440.dp) - gap * 3) / 4
        val big = small * 2 + gap
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                CoverTile(most[0], big, 12.dp, "Play", { onMore(most[0]) }) { vm.play(most, 0) }
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    (1 until MOST_SHOWN).chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            pair.forEach { i -> CoverTile(most[i], small, 12.dp, "Play", { onMore(most[i]) }) { vm.play(most, i) } }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Caption(most[0].title, "Played ${countOf(vm.plays[most[0].id] ?: 0, "time")}")
        }
    }
}

@Composable
private fun PlaylistPair(pair: List<Playlist>, byId: Map<Long, Track>, onOpen: (Overlay) -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        val side = minOf((maxWidth - 16.dp) / 2, 232.dp)
        Row(Modifier.padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            pair.forEach { playlist ->
                val songs = remember(playlist, byId) { playlist.trackIds.mapNotNull { byId[it] } }
                Column(
                    Modifier
                        .width(side)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onOpen(Overlay.Detail(DetailSource.Playlist(playlist.id))) }
                ) {
                    Collage(remember(songs) { collageOf(songs) }, FrostIcons.Playlist, side, 12.dp)
                    Spacer(Modifier.height(8.dp))
                    Caption(playlist.name, if (songs.isEmpty()) "No songs yet" else countOf(songs.size, "song"))
                }
            }
        }
    }
}
