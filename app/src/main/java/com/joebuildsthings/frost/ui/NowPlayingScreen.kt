package com.joebuildsthings.frost.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.AccentTint
import com.joebuildsthings.frost.ui.theme.BgTop
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.LocalPalette
import com.joebuildsthings.frost.ui.theme.PlexMono
import com.joebuildsthings.frost.ui.theme.glassFlat
import com.joebuildsthings.frost.ui.turntable.Turntable
import kotlinx.coroutines.delay

/**
 * The album colour carries into two places only, the play button and the progress line. On a
 * light theme the extracted pastel is darkened so it holds contrast on a light page.
 */
private fun albumTone(c: Color, dark: Boolean): Color {
    if (dark) return c
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[1] = hsv[1].coerceAtLeast(0.45f)
    hsv[2] = 0.42f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
fun NowPlayingScreen(vm: FrostViewModel, glowColors: List<Color>?, onBack: () -> Unit) {
    val track = vm.current
    val context = LocalContext.current
    val dark = LocalPalette.current.dark
    // What fills the middle of the screen: the turntable, the lyrics or the queue.
    var mode by rememberSaveable { mutableIntStateOf(MODE_DISC) }
    var showSleep by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrub by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            if (!scrubbing) position = vm.positionMs().coerceAtLeast(0L)
            delay(if (vm.isPlaying) 250L else 900L)
        }
    }
    LaunchedEffect(track?.id) {
        scrubbing = false
        scrub = 0f
        position = vm.positionMs().coerceAtLeast(0L)
    }

    val duration = vm.durationMs().takeIf { it > 0L } ?: (track?.durationMs ?: 0L)
    val fraction = when {
        duration <= 0L -> 0f
        scrubbing -> scrub
        else -> (position.toFloat() / duration).coerceIn(0f, 1f)
    }
    val tone by animateColorAsState(
        albumTone(glowColors?.firstOrNull() ?: Accent, dark),
        tween(400),
        label = "albumTone"
    )
    val onTone = if (dark) Color(0xFF14161C) else Color.White
    val canPlay = track != null || vm.tracks.isNotEmpty()

    Column(
        Modifier
            .fillMaxSize()
            .background(BgTop)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close player", tint = InkMuted)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Playing from", color = InkMuted, fontSize = 13.sp, maxLines = 1)
                Text(
                    track?.album ?: "Your library",
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            IconButton(onClick = { mode = if (mode == MODE_LYRICS) MODE_DISC else MODE_LYRICS }) {
                Icon(
                    FrostIcons.Lyrics,
                    contentDescription = if (mode == MODE_LYRICS) "Hide lyrics" else "Lyrics",
                    tint = if (mode == MODE_LYRICS) Ink else InkMuted
                )
            }
            IconButton(onClick = { mode = if (mode == MODE_QUEUE) MODE_DISC else MODE_QUEUE }) {
                Icon(
                    FrostIcons.QueueMusic,
                    contentDescription = if (mode == MODE_QUEUE) "Hide queue" else "Queue",
                    tint = if (mode == MODE_QUEUE) Ink else InkMuted
                )
            }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Crossfade(targetState = mode, animationSpec = tween(280), label = "nowPlayingMode") { m ->
                when (m) {
                    MODE_QUEUE -> QueueList(vm)
                    MODE_LYRICS -> {
                        val clock = remember(track?.id) { EntranceClock() }
                        CompositionLocalProvider(LocalEntrance provides clock) {
                            LyricsPanel(vm, track)
                        }
                    }
                    else -> Turntable(
                        track = track,
                        playing = vm.playWhenReady,
                        fraction = fraction,
                        onToggle = { if (canPlay) vm.togglePlay() }
                    )
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    track?.title ?: "Nothing playing",
                    color = Ink,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    track?.artist ?: "Pick a song to start",
                    color = InkMuted,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (track != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        linerNote(track, vm.plays[track.id] ?: 0),
                        color = InkMuted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontFamily = PlexMono,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val favorite = track != null && track.id in vm.favorites
            IconButton(onClick = { if (track != null) vm.toggleFavorite(track.id) }, enabled = track != null) {
                Icon(
                    if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (favorite) "Remove from favorites" else "Add to favorites",
                    tint = if (favorite) Ink else InkMuted
                )
            }
        }

        Slider(
            value = fraction,
            enabled = track != null && duration > 0L,
            onValueChange = {
                scrubbing = true
                scrub = it
            },
            onValueChangeFinished = {
                vm.seekTo((scrub * duration).toLong())
                position = (scrub * duration).toLong()
                scrubbing = false
            },
            colors = SliderDefaults.colors(
                thumbColor = Ink,
                activeTrackColor = tone,
                inactiveTrackColor = AccentTint
            ),
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                formatDuration(if (scrubbing) (scrub * duration).toLong() else position),
                color = InkMuted,
                fontSize = 12.sp,
                fontFamily = PlexMono
            )
            Text(formatDuration(duration), color = InkMuted, fontSize = 12.sp, fontFamily = PlexMono)
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { vm.toggleShuffle() }, modifier = Modifier.size(48.dp)) {
                Icon(FrostIcons.Shuffle, contentDescription = "Shuffle", tint = if (vm.shuffle) Ink else InkMuted)
            }
            TransportKey(FrostIcons.SkipPrevious, "Previous song", enabled = track != null) { vm.previous() }
            val playSource = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .pressScale(playSource, 0.97f)
                    .size(width = 88.dp, height = 72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (canPlay) tone else AccentTint)
                    .clickable(
                        enabled = canPlay,
                        interactionSource = playSource,
                        indication = LocalIndication.current
                    ) { vm.togglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (vm.playWhenReady) FrostIcons.Pause else FrostIcons.Play,
                    contentDescription = if (vm.playWhenReady) "Pause" else "Play",
                    tint = if (canPlay) onTone else InkMuted,
                    modifier = Modifier.size(28.dp)
                )
            }
            TransportKey(FrostIcons.SkipNext, "Next song", enabled = track != null) { vm.next() }
            IconButton(onClick = { vm.cycleRepeat() }, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) FrostIcons.RepeatOne else FrostIcons.Repeat,
                    contentDescription = "Repeat",
                    tint = if (vm.repeatMode != Player.REPEAT_MODE_OFF) Ink else InkMuted
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SleepButton(vm, Modifier.weight(1f)) { showSleep = true }
            GhostButton(speedLabel(vm.speed), { vm.cycleSpeed() }, Modifier.weight(1f))
            GhostButton("Share", { if (track != null) shareTrack(context, track) }, Modifier.weight(1f), Icons.Rounded.Share)
        }
    }

    if (showSleep) {
        GlassDialog(onDismiss = { showSleep = false }) {
            DialogTitle("Sleep timer")
            Spacer(Modifier.height(16.dp))
            SleepChips(vm)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Done", { showSleep = false })
        }
    }
}

private const val MODE_DISC = 0
private const val MODE_LYRICS = 1
private const val MODE_QUEUE = 2

/** The liner note: track number, album and how often this song was played. */
private fun linerNote(track: Track, plays: Int): String = buildList {
    if (track.trackNo > 0) add("%02d".format(track.trackNo))
    add(track.album)
    add(if (plays == 1) "1 play" else "$plays plays")
}.joinToString(" · ")

@Composable
private fun TransportKey(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .pressScale(source, 0.97f)
            .size(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .glassFlat(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, interactionSource = source, indication = LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) Ink else InkMuted, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SleepButton(vm: FrostViewModel, modifier: Modifier, onClick: () -> Unit) {
    val end = vm.sleepEndsAt
    if (vm.sleepEndOfTrack) {
        GhostButton("After this song", onClick, modifier, FrostIcons.Timer)
    } else if (end == 0L) {
        GhostButton("Sleep timer", onClick, modifier, FrostIcons.Timer)
    } else {
        val now by produceState(System.currentTimeMillis(), end) {
            while (true) {
                value = System.currentTimeMillis()
                delay(1000L)
            }
        }
        val left = ((end - now) / 1000L).coerceAtLeast(0L)
        GhostButton("%d:%02d left".format(left / 60L, left % 60L), onClick, modifier, FrostIcons.Timer)
    }
}

@Composable
private fun QueueList(vm: FrostViewModel) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (vm.queueIndex - 2).coerceAtLeast(0))
    LaunchedEffect(vm.queueIndex, vm.queue.size) {
        if (vm.queue.isNotEmpty()) {
            val activeIndex = vm.queueIndex.coerceIn(0, vm.queue.lastIndex)
            state.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }
    if (vm.queue.isEmpty()) {
        Text("The queue is empty.", color = InkMuted, fontSize = 15.sp)
    } else {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(vm.queue) { index, t ->
                QueueRow(t, active = index == vm.queueIndex) { vm.jumpTo(index) }
            }
        }
    }
}

@Composable
private fun QueueRow(track: Track, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .glassFlat(RoundedCornerShape(16.dp))
            .background(if (active) AccentTint else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(track.albumId, 96, Modifier.size(40.dp), 12.dp, 18.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (active) Accent else Ink,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                track.artist,
                color = InkMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun speedLabel(s: Float): String =
    if (s == s.toInt().toFloat()) "${s.toInt()}x" else "${s}x"
