package com.joebuildsthings.frost.ui.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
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
import androidx.media3.common.Player
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.FrostIcons
import com.joebuildsthings.frost.ui.IconAction
import com.joebuildsthings.frost.ui.PlayButton
import com.joebuildsthings.frost.ui.animationsOff
import com.joebuildsthings.frost.ui.formatDuration
import com.joebuildsthings.frost.ui.pressScale
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Heart
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import kotlinx.coroutines.delay

/** What is playing, who by, and whether it is a favorite. */
@Composable
internal fun NowPlayingTitle(track: Track?, favorite: Boolean, onArtist: (() -> Unit)?, onFavorite: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp),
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

/** The rest of the player, one tap away and named: lyrics, queue, sleep timer, speed. */
@Composable
internal fun Extras(
    vm: FrostViewModel,
    lyricsOpen: Boolean,
    onLyrics: () -> Unit,
    onQueue: () -> Unit,
    onSleep: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        val each = Modifier.weight(1f)
        Extra("Lyrics", if (lyricsOpen) "Hide lyrics" else "Show lyrics", lyricsOpen, onLyrics, each) { tint ->
            Icon(FrostIcons.Lyrics, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Extra("Queue", "Show queue", false, onQueue, each) { tint ->
            Icon(FrostIcons.QueueMusic, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        val sleep = sleepLeft(vm)
        Extra(sleep?.label ?: "Sleep", sleep?.spoken ?: "Sleep timer is off", sleep != null, onSleep, each) { tint ->
            Icon(FrostIcons.Timer, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        val speed = speedLabel(vm.speed)
        Extra("Speed", if (vm.speed == 1f) "Playback speed is normal" else "Playback speed is $speed times", vm.speed != 1f, { vm.cycleSpeed() }, each) { tint ->
            Text("${speed}x", color = tint, style = FrostType.row, maxLines = 1)
        }
    }
}

@Composable
private fun Extra(
    label: String,
    description: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    glyph: @Composable (Color) -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val tint = if (on) Accent else Ink
    val labelColor = if (on) Accent else InkMuted
    Column(
        modifier
            .heightIn(min = 52.dp)
            .pressScale(source)
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = source, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // As tall as the one glyph that is text, so the labels line up at any font size.
        val glyphHeight = with(LocalDensity.current) { FrostType.row.lineHeight.toDp() }.coerceAtLeast(24.dp)
        Box(
            Modifier
                .height(glyphHeight)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center
        ) { glyph(tint) }
        BasicText(
            label,
            color = { labelColor },
            style = FrostType.tab,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = FrostType.tab.fontSize),
            modifier = Modifier
                .padding(top = 2.dp)
                .clearAndSetSemantics { }
        )
    }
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
