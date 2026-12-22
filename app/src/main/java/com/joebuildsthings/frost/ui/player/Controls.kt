package com.joebuildsthings.frost.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.LyricsState
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.lyrics.Lrc
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.IconAction
import com.joebuildsthings.frost.ui.PlayButton
import com.joebuildsthings.frost.ui.animationsOff
import com.joebuildsthings.frost.ui.formatDuration
import com.joebuildsthings.frost.ui.pressScale
import com.joebuildsthings.frost.ui.settings.Choice
import com.joebuildsthings.frost.ui.settings.ChoiceSheet
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Heart
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.glassPanel
import kotlin.math.abs
import kotlinx.coroutines.delay

/** What is playing, who by, and whether it is a favorite. */
@Composable
internal fun NowPlayingTitle(track: Track?, favorite: Boolean, onArtist: (() -> Unit)?, onFavorite: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            RunningTitle(track?.title ?: "Nothing is playing")
            if (track == null) {
                Text("Pick a song in your library to start.", color = InkMuted, style = FrostType.body)
            } else if (track.artist.isNotBlank()) {
                Text(
                    track.artist,
                    color = InkMuted,
                    style = FrostType.row,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = onArtist != null, onClickLabel = "Open artist", role = Role.Button) { onArtist?.invoke() }
                        .padding(top = 2.dp, bottom = 10.dp)
                )
            }
        }
        if (track != null) {
            IconAction(
                if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (favorite) "Remove from favorites" else "Add to favorites",
                onFavorite,
                tint = if (favorite) Heart else Ink,
                iconSize = 26.dp
            )
        }
    }
}

/** One line. A title too long for it fades out at the end and runs past, unless animations are off. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RunningTitle(title: String) {
    val still = animationsOff()
    var room by remember { mutableIntStateOf(0) }
    var length by remember(title) { mutableIntStateOf(0) }
    val runs = !still && length > room
    Text(
        title,
        color = Ink,
        style = FrostType.song,
        maxLines = 1,
        overflow = if (still) TextOverflow.Ellipsis else TextOverflow.Clip,
        onTextLayout = { length = it.size.width },
        modifier = Modifier
            .fillMaxWidth()
            .semantics { heading() }
            .onSizeChanged { room = it.width }
            .then(if (runs) Modifier.fadedEnd() else Modifier)
            .then(if (still) Modifier else Modifier.basicMarquee(initialDelayMillis = 2_000, repeatDelayMillis = 2_000))
    )
}

private fun Modifier.fadedEnd(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fade = 28.dp.toPx()
        drawRect(
            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width),
            blendMode = BlendMode.DstIn
        )
    }

/** Shuffle, previous, play, next, repeat. */
@Composable
internal fun Transport(vm: FrostViewModel, playSize: Dp, modifier: Modifier = Modifier) {
    val loaded = vm.current != null
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        ModeAction(FrostIcons.Shuffle, if (vm.shuffle) "Shuffle is on" else "Shuffle is off", vm.shuffle) { vm.toggleShuffle() }
        IconAction(FrostIcons.SkipPrevious, "Previous song", { vm.previous() }, Modifier.size(56.dp), enabled = loaded, iconSize = 38.dp)
        PlayButton(vm.playWhenReady, { vm.togglePlay() }, playSize, enabled = loaded || vm.tracks.isNotEmpty())
        IconAction(FrostIcons.SkipNext, "Next song", { vm.next() }, Modifier.size(56.dp), enabled = loaded, iconSize = 38.dp)
        val one = vm.repeatMode == Player.REPEAT_MODE_ONE
        val on = vm.repeatMode != Player.REPEAT_MODE_OFF
        ModeAction(
            if (one) FrostIcons.RepeatOne else FrostIcons.Repeat,
            if (one) "Repeating this song" else if (on) "Repeating the queue" else "Repeat is off",
            on
        ) { vm.cycleRepeat() }
    }
}

/** A mode that stays on until turned off. The dot says so without relying on colour. */
@Composable
private fun ModeAction(icon: ImageVector, description: String, on: Boolean, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.BottomCenter) {
        IconAction(icon, description, onClick, tint = if (on) Accent else InkMuted)
        if (on) {
            Box(
                Modifier
                    .padding(bottom = 4.dp)
                    .size(5.dp)
                    .background(Accent, CircleShape)
            )
        }
    }
}

/**
 * The line being sung, which opens the lyrics, and the queue beside it. Without timed lyrics on the
 * phone it just says Lyrics.
 */
@Composable
internal fun LyricBar(
    vm: FrostViewModel,
    lyricsOpen: Boolean,
    onLyrics: () -> Unit,
    onQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(vm.current?.id) { vm.peekLyrics(vm.current) }
    val line = if (lyricsOpen) null else sungLine(vm)
    val shape = RoundedCornerShape(20.dp)
    val still = animationsOff()
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier
                .weight(1f)
                .glassPanel(shape)
                .clickable(enabled = vm.current != null, role = Role.Button, onClick = onLyrics)
                .semantics { contentDescription = if (lyricsOpen) "Hide lyrics" else "Show lyrics" }
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(FrostIcons.Lyrics, contentDescription = null, tint = if (lyricsOpen) Accent else Ink, modifier = Modifier.size(24.dp))
            AnimatedContent(
                line ?: if (lyricsOpen) "Hide lyrics" else "Lyrics",
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
                    .clearAndSetSemantics { },
                transitionSpec = {
                    if (still) EnterTransition.None togetherWith ExitTransition.None else fadeIn(tween(200)) togetherWith fadeOut(tween(120))
                },
                label = "line"
            ) { text ->
                Text(text, color = Ink, style = FrostType.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(
            Modifier
                .glassPanel(shape)
                .clickable(role = Role.Button, onClick = onQueue)
                .size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(FrostIcons.QueueMusic, contentDescription = "Show queue", tint = Ink, modifier = Modifier.size(24.dp))
        }
    }
}

/** The timed line at this moment, or null when there is none to show. */
@Composable
private fun sungLine(vm: FrostViewModel): String? {
    val lines = (vm.lyrics as? LyricsState.Ready)?.lyrics?.synced.orEmpty()
    if (lines.isEmpty()) return null
    var at by remember(lines) { mutableIntStateOf(Lrc.activeIndex(lines, vm.positionMs())) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(lines, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                at = Lrc.activeIndex(lines, vm.positionMs())
                delay(if (vm.isPlaying) 200L else 800L)
            }
        }
    }
    return lines.getOrNull(at)?.text?.takeIf { it.isNotBlank() }
}

/** A running sleep timer or an unusual speed, up where it is noticed. Nothing at all when both are off. */
@Composable
internal fun RunningNotes(vm: FrostViewModel, onSleep: () -> Unit, onSpeed: () -> Unit) {
    val sleep = sleepLeft(vm)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (sleep != null) Note(sleep.label, sleep.spoken, onSleep) { Icon(FrostIcons.Timer, null, Modifier.size(18.dp), tint = Ink) }
        if (vm.speed != 1f) {
            val speed = speedLabel(vm.speed)
            Note("${speed}x", "Playback speed is $speed times", onSpeed)
        }
    }
}

@Composable
private fun Note(label: String, spoken: String, onClick: () -> Unit, icon: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = spoken }
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Text(label, color = Ink, style = FrostType.time, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
    }
}

private val Speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

@Composable
internal fun SpeedSheet(vm: FrostViewModel, onDismiss: () -> Unit) {
    ChoiceSheet(
        "Speed", "Changes how fast songs play. The pitch stays the same.",
        Speeds.map { Choice(it, if (it == 1f) "Normal" else "${speedLabel(it)}x") },
        Speeds.minBy { abs(it - vm.speed) }, onDismiss
    ) { vm.updateSpeed(it) }
}

private class SleepLeft(val label: String, val spoken: String)

/** What the sleep timer has left, or null when it is off. */
@Composable
private fun sleepLeft(vm: FrostViewModel): SleepLeft? {
    if (vm.sleepEndOfTrack) return SleepLeft("This song", "Sleep timer stops after this song")
    val end = vm.sleepEndsAt
    if (end == 0L) return null
    val left by produceState((end - System.currentTimeMillis()).coerceAtLeast(0L), end) {
        while (true) {
            value = (end - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(1_000L)
        }
    }
    // Spoken in whole minutes, or a screen reader would start over every second.
    val minutes = (left + 59_999L) / 60_000L * 60_000L
    return SleepLeft(formatDuration(left), "Sleep timer stops in ${spokenTime(minutes)}")
}

/** 1, 1.25, 1.5: no trailing zero. */
internal fun speedLabel(speed: Float): String =
    if (speed == speed.toInt().toFloat()) speed.toInt().toString() else speed.toString()
