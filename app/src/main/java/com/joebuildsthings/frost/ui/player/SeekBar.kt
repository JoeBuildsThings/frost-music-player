package com.joebuildsthings.frost.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.formatDuration
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted

/** Half the widest thumb. The slider keeps this much free at each end, so the bar starts [margin] in. */
private val ThumbInset = 10.dp

/** A screen reader reads the bar out whenever its state changes, so while playing it only changes this often. */
private const val SPOKEN_STEP_MS = 10_000L

/**
 * Drag or tap to move through the song. Nothing is heard until the finger lifts; the time on the
 * left shows where that will be. The bar itself starts and ends 24 dp from the sides.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeekBar(head: Playhead, enabled: Boolean, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    var scrub by remember(head) { mutableStateOf<Float?>(null) }
    val seek: (Float) -> Unit = {
        val target = positionAt(it, head.duration)
        onSeek(target)
        head.position = target
        scrub = null
    }
    val shown = scrub?.let { positionAt(it, head.duration) } ?: head.position
    val usable = enabled && head.duration > 0L
    val spoken by remember(head) { derivedStateOf { head.position / SPOKEN_STEP_MS * SPOKEN_STEP_MS } }
    val spokenNow = if (scrub != null) shown else spoken
    val source = remember { MutableInteractionSource() }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy((-10).dp)) {
        Slider(
            value = scrub ?: head.fraction,
            onValueChange = { scrub = it },
            onValueChangeFinished = { scrub?.let(seek) },
            enabled = usable,
            interactionSource = source,
            thumb = { Thumb(held = scrub != null, enabled = usable) },
            track = { Bar(it.value) },
            modifier = Modifier
                .padding(horizontal = 24.dp - ThumbInset)
                .height(48.dp)
                // Keeps a drag that starts downwards on the bar from pulling the player shut.
                .draggable(rememberDraggableState { }, Orientation.Vertical)
                .clearAndSetSemantics {
                    contentDescription = "Song position"
                    stateDescription = "${spokenTime(spokenNow)} of ${spokenTime(head.duration)}"
                    progressBarRangeInfo = ProgressBarRangeInfo(fractionOf(spokenNow, head.duration), 0f..1f)
                    if (usable) {
                        setProgress {
                            seek(it)
                            true
                        }
                    } else {
                        disabled()
                    }
                }
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                // The bar above already says both times.
                .clearAndSetSemantics { },
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatDuration(shown), color = if (scrub != null) Ink else InkMuted, style = FrostType.time)
            Text(formatDuration(head.duration), color = InkMuted, style = FrostType.time)
        }
    }
}

@Composable
private fun Thumb(held: Boolean, enabled: Boolean) {
    val size by animateDpAsState(if (held) ThumbInset * 2 else 14.dp, tween(120), label = "thumb")
    val color = Accent
    Canvas(Modifier.size(ThumbInset * 2)) {
        if (enabled) drawCircle(color, radius = size.toPx() / 2f)
    }
}

@Composable
private fun Bar(fraction: Float) {
    val filled = Accent
    val rest = Ink.copy(alpha = 0.2f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
    ) {
        val round = CornerRadius(size.height / 2f)
        val done = size.width * fraction
        drawRoundRect(rest, cornerRadius = round)
        if (done > 0f) {
            drawRoundRect(
                filled,
                topLeft = Offset(if (rtl) size.width - done else 0f, 0f),
                size = Size(done, size.height),
                cornerRadius = round
            )
        }
    }
}
