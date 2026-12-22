package com.joebuildsthings.frost.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.ui.theme.OnAccent
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.barHazeStyle
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.ui.theme.glassEdge
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

@Composable
fun MiniPlayer(vm: FrostViewModel, hazeState: HazeState, padNav: Boolean, onOpen: () -> Unit) {
    val track = vm.current ?: return
    val shape = RoundedCornerShape(24.dp)
    Row(
        (if (padNav) Modifier.navigationBarsPadding() else Modifier)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(shape)
            .hazeEffect(state = hazeState, style = barHazeStyle())
            .glassEdge(shape)
            .clickable(onClick = onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(track.albumId, 128, Modifier.size(46.dp), 14.dp)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                track.title,
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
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
        IconButton(onClick = { vm.previous() }) {
            Icon(FrostIcons.SkipPrevious, contentDescription = "Previous song", tint = Ink)
        }
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Accent)
                .clickable { vm.togglePlay() },
            contentAlignment = Alignment.Center
        ) {
            Crossfade(targetState = vm.playWhenReady, animationSpec = tween(160), label = "miniplay") { playing ->
                Icon(
                    if (playing) FrostIcons.Pause else FrostIcons.Play,
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = OnAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        IconButton(onClick = { vm.next() }) {
            Icon(FrostIcons.SkipNext, contentDescription = "Next song", tint = Ink)
        }
    }
}
