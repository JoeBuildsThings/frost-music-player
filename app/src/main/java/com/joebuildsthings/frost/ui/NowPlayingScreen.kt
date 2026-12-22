package com.joebuildsthings.frost.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.R
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.player.CoverArt
import com.joebuildsthings.frost.ui.player.GlassButton
import com.joebuildsthings.frost.ui.player.ThawMath
import com.joebuildsthings.frost.ui.player.ThawSeek
import com.joebuildsthings.frost.ui.player.ThawState
import com.joebuildsthings.frost.ui.player.ThawSurface
import com.joebuildsthings.frost.ui.player.heartFor
import com.joebuildsthings.frost.ui.player.milkFor
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.AccentTint
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.LocalPalette
import com.joebuildsthings.frost.ui.theme.glassFlat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Anybody, slightly narrow, for song titles. Covers Yoruba and other accented Latin. */
val TitleFont = FontFamily(Font(R.font.anybody_title))

@Composable
fun NowPlayingScreen(vm: FrostViewModel, onBack: () -> Unit) {
    val track = vm.current
    val context = LocalContext.current
    val palette = LocalPalette.current
    val density = LocalDensity.current
    val still = animationsOff()
    // What fills the middle of the screen: the album art, the lyrics or the queue.
    var mode by rememberSaveable { mutableIntStateOf(MODE_ART) }
    var showSleep by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrub by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        while (true) {
            if (!scrubbing) position = vm.positionMs().coerceAtLeast(0L)
            delay(if (vm.isPlaying) 300L else 900L)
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

    val thaw = remember { ThawState() }
    val cover by produceState<CoverArt?>(null, track?.albumId, palette) {
        value = withContext(Dispatchers.IO) { CoverArt.load(context, track?.albumId ?: 0L, palette) }
    }
    val open by animateFloatAsState(
        targetValue = if (mode == MODE_ART && track != null) 1f else 0f,
        animationSpec = tween(if (still) 0 else 380),
        label = "open"
    )
    val played = remember { Animatable(fraction) }
    LaunchedEffect(fraction) {
        if (still || scrubbing || !ThawMath.isJump(played.value, fraction)) {
            played.snapTo(fraction)
        } else {
            played.animateTo(fraction, tween(340))
        }
    }
    val topInset = WindowInsets.statusBars.getTop(density).toFloat()
    SideEffect {
        thaw.cover = cover
        thaw.milk = milkFor(palette)
        thaw.iceVeil = if (palette.dark) ThawMath.DARK_FROST_VEIL else ThawMath.FROST_VEIL
        thaw.dp = density.density
        thaw.top = topInset
        thaw.open = open
        thaw.played = played.value
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(milkFor(palette))
            .onGloballyPositioned { thaw.coordinates = it }
    ) {
        Crossfade(targetState = cover, animationSpec = tween(if (still) 0 else 320), label = "cover") { shown ->
            if (shown != null) ThawSurface(thaw, shown, Modifier.fillMaxSize())
        }

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassButton(thaw, Icons.Rounded.KeyboardArrowDown, "Close player", onBack, 48.dp, 30.dp)
                GlassButton(thaw, FrostIcons.More, "More", { showMore = true }, 48.dp, 26.dp, enabled = track != null)
            }

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                if (mode == MODE_QUEUE) {
                    QueueList(vm)
                } else if (mode == MODE_LYRICS) {
                    val clock = remember(track?.id) { EntranceClock() }
                    CompositionLocalProvider(LocalEntrance provides clock) {
                        LyricsPanel(vm, track)
                    }
                } else if (track == null) {
                    Text("Nothing is playing yet.", color = InkMuted, fontSize = 15.sp)
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)
            ) {
                GlassButton(thaw, FrostIcons.SkipPrevious, "Previous song", { vm.previous() }, 68.dp, 34.dp, enabled = track != null, group = PLAYBACK)
                GlassButton(
                    thaw,
                    if (vm.playWhenReady) FrostIcons.Pause else FrostIcons.Play,
                    if (vm.playWhenReady) "Pause" else "Play",
                    { vm.togglePlay() },
                    96.dp,
                    50.dp,
                    enabled = track != null || vm.tracks.isNotEmpty(),
                    group = PLAYBACK
                )
                GlassButton(thaw, FrostIcons.SkipNext, "Next song", { vm.next() }, 68.dp, 34.dp, enabled = track != null, group = PLAYBACK)
            }

            ThawSeek(
                state = thaw,
                fraction = fraction,
                durationMs = duration,
                enabled = track != null && duration > 0L,
                onScrub = {
                    scrubbing = true
                    scrub = it
                },
                onSeek = {
                    vm.seekTo((it * duration).toLong())
                    position = (it * duration).toLong()
                    scrubbing = false
                },
                modifier = Modifier.onGloballyPositioned { row ->
                    val surface = thaw.coordinates
                    if (surface != null && surface.isAttached) {
                        thaw.bottom = surface.localBoundingBoxOf(row, clipBounds = false).center.y
                    }
                }
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        track?.title ?: "Nothing playing",
                        color = Ink,
                        fontFamily = TitleFont,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        track?.artist ?: "",
                        color = InkMuted,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val favorite = track != null && track.id in vm.favorites
                SheetAction(
                    if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (favorite) "Remove from favorites" else "Add to favorites",
                    active = favorite,
                    tint = if (favorite) heartFor(palette) else Ink,
                    fill = Color.Transparent,
                    onClick = { if (track != null) vm.toggleFavorite(track.id) }
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SheetAction(FrostIcons.Shuffle, "Shuffle", vm.shuffle) { vm.toggleShuffle() }
                SheetAction(FrostIcons.Lyrics, if (mode == MODE_LYRICS) "Hide lyrics" else "Lyrics", mode == MODE_LYRICS) {
                    mode = if (mode == MODE_LYRICS) MODE_ART else MODE_LYRICS
                }
                SheetAction(FrostIcons.QueueMusic, if (mode == MODE_QUEUE) "Hide queue" else "Queue", mode == MODE_QUEUE) {
                    mode = if (mode == MODE_QUEUE) MODE_ART else MODE_QUEUE
                }
                SleepAction(vm) { showSleep = true }
                SheetAction(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) FrostIcons.RepeatOne else FrostIcons.Repeat,
                    when (vm.repeatMode) {
                        Player.REPEAT_MODE_ONE -> "Repeat, this song"
                        Player.REPEAT_MODE_ALL -> "Repeat, all songs"
                        else -> "Repeat, off"
                    },
                    vm.repeatMode != Player.REPEAT_MODE_OFF
                ) { vm.cycleRepeat() }
            }
        }
    }

    if (showSleep) {
        GlassDialog(onDismiss = { showSleep = false }) {
            DialogTitle("Sleep timer")
            Spacer(Modifier.height(14.dp))
            SleepChips(vm)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Done", { showSleep = false })
        }
    }
    if (showMore && track != null) {
        GlassDialog(onDismiss = { showMore = false }) {
            DialogTitle(track.title)
            Spacer(Modifier.height(8.dp))
            MenuItem("Speed ${speedLabel(vm.speed)}", FrostIcons.Speed) { vm.cycleSpeed() }
            MenuItem("Share", Icons.Rounded.Share) {
                showMore = false
                shareTrack(context, track)
            }
        }
    }
}

/** A plain control on the frost, where glass would have nothing to bend. */
@Composable
private fun SheetAction(
    icon: ImageVector,
    description: String,
    active: Boolean,
    tint: Color = if (active) Accent else Ink,
    fill: Color = if (active) AccentTint else Color.Transparent,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(26.dp))
    }
}

/** Previous, play and next share one ink colour. */
private const val PLAYBACK = "playback"

private const val MODE_ART = 0
private const val MODE_LYRICS = 1
private const val MODE_QUEUE = 2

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

@Composable
private fun SleepAction(vm: FrostViewModel, onClick: () -> Unit) {
    val end = vm.sleepEndsAt
    if (!vm.sleepEndOfTrack && end == 0L) {
        SheetAction(FrostIcons.Timer, "Sleep timer", false, onClick = onClick)
        return
    }
    val now by produceState(System.currentTimeMillis(), end) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val left = ((end - now) / 1000L).coerceAtLeast(0L)
    TextCircle(if (vm.sleepEndOfTrack) "End" else "%d:%02d".format(left / 60L, left % 60L), onClick, active = true)
}
