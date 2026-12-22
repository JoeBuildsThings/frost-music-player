package com.joebuildsthings.frost.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.joebuildsthings.frost.ui.formatDuration
import kotlin.math.roundToInt

private val DarkInk = Color(0xFF0B2230)

/** Ties a spot to the surface and returns the ink colour that reads on it. */
@Composable
private fun glassInk(state: ThawState, spot: GlassSpot, pressed: Boolean = false): Color {
    RegisterGlass(state, spot)
    val look by remember(state, spot) { derivedStateOf { state.lookOf(spot) } }
    spot.veil = animateFloatAsState(look.veil, tween(260), label = "veil")
    spot.whiteness = animateFloatAsState(if (look.darkInk) 1f else 0f, tween(260), label = "whiteness")
    spot.swell = animateFloatAsState(
        if (pressed) 1f else 0f,
        spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "swell"
    )
    val ink by animateColorAsState(if (look.darkInk) DarkInk else Color.White, tween(260), label = "ink")
    return ink
}

@Composable
fun GlassButton(
    state: ThawState,
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    group: String? = null
) {
    val spot = remember(group) { GlassSpot(group) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = glassInk(state, spot, pressed)
    Box(
        modifier
            .size(size)
            .glassSpot(spot)
            .clip(CircleShape)
            .clickable(
                interactionSource = source,
                indication = ripple(color = ink),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) ink else ink.copy(alpha = 0.45f),
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * The seek bar: a pill of glass riding the edge of the ice. Drag it, or tap anywhere along
 * its row. The row spans the full screen, so the pill and the edge always agree.
 */
@Composable
fun ThawSeek(
    state: ThawState,
    fraction: Float,
    durationMs: Long,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    // Text is thinner than an icon, so the pill never goes fully clear.
    val spot = remember { GlassSpot(leastVeil = 0.5f) }
    val ink = glassInk(state, spot)
    val margin = with(LocalDensity.current) { 14.dp.toPx() }
    var rowWidth by remember { mutableIntStateOf(0) }
    var pillWidth by remember { mutableIntStateOf(0) }
    val scrub by rememberUpdatedState(onScrub)
    val seek by rememberUpdatedState(onSeek)
    val live by rememberUpdatedState(fraction)
    val elapsed = formatDuration((fraction * durationMs).toLong())
    val total = formatDuration(durationMs)

    fun pillLeft(at: Float): Float {
        val furthest = rowWidth - pillWidth - margin
        return if (furthest <= margin) margin else (at * rowWidth - pillWidth / 2f).coerceIn(margin, furthest)
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .onSizeChanged { rowWidth = it.width }
            .clearAndSetSemantics {
                contentDescription = "Song position"
                stateDescription = "$elapsed of $total"
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                if (enabled) {
                    setProgress { seek(it.coerceIn(0f, 1f)); true }
                } else {
                    disabled()
                }
            }
            .then(
                if (!enabled) Modifier else Modifier
                    .pointerInput(Unit) {
                        detectTapGestures { at ->
                            val left = pillLeft(live)
                            if (at.x < left || at.x > left + pillWidth) {
                                seek((at.x / size.width).coerceIn(0f, 1f))
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        var grab = 0f
                        var target = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { at ->
                                val left = pillLeft(live)
                                // Held by the pill, it moves with the finger instead of jumping to it.
                                val onPill = at.x >= left && at.x <= left + pillWidth
                                grab = if (onPill) at.x - live * size.width else 0f
                                target = live
                            },
                            onDragEnd = { seek(target) },
                            onDragCancel = { seek(target) }
                        ) { change, _ ->
                            change.consume()
                            target = ((change.position.x - grab) / size.width).coerceIn(0f, 1f)
                            scrub(target)
                        }
                    }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            Modifier
                .offset { IntOffset(pillLeft(fraction).roundToInt(), 0) }
                .onSizeChanged { pillWidth = it.width }
                .height(44.dp)
                .glassSpot(spot)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "$elapsed of $total",
                color = ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}
