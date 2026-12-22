package com.joebuildsthings.frost.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.animationsOff
import com.joebuildsthings.frost.ui.theme.Accent
import com.joebuildsthings.frost.ui.theme.AccentTint
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import kotlin.math.roundToInt

private val MinColumn = 48.dp
private val ThumbRadius = 10.dp

/** Room above and below the track, so a thumb at either end stays whole. */
private val TrackInset = 16.dp

/** The nearest whole decibel inside the phone's range, so every step is one you can read. */
private fun snapLevel(level: Float, min: Int, max: Int): Int =
    ((level / 100f).roundToInt() * 100).coerceIn(min, max)

/**
 * The bands side by side, standing up like the sliders on a mixer, with one line through their
 * thumbs showing the shape of the sound. Narrow screens with many bands scroll sideways rather
 * than shrink the targets.
 */
@Composable
internal fun BandSliders(
    freqs: List<Int>,
    levels: List<Int>,
    min: Int,
    max: Int,
    on: Boolean,
    modifier: Modifier = Modifier,
    onLevel: (band: Int, level: Int) -> Unit
) {
    var held by remember { mutableIntStateOf(-1) }
    val still = animationsOff()
    val heights: List<State<Float>> = levels.mapIndexed { i, level ->
        animateFloatAsState(
            (level.coerceIn(min, max) - min) / (max - min).toFloat(),
            if (held == i || still) snap() else tween(220),
            label = "band"
        )
    }
    val zero = (0f - min).coerceIn(0f, (max - min).toFloat()) / (max - min)
    val tone = if (on) Accent else InkMuted
    val fill = if (on) AccentTint else InkMuted.copy(alpha = 0.12f)
    val groove = InkMuted.copy(alpha = 0.32f)
    val path = remember { Path() }

    BoxWithConstraints(modifier) {
        val room = maxWidth - 40.dp
        val column = maxOf(MinColumn, room / freqs.size)
        val short = column / LocalDensity.current.fontScale < 56.dp
        // Low to high runs left to right everywhere, like the numbers themselves.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                Modifier
                    .fillMaxHeight()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .width(column * freqs.size)
            ) {
                Labels(levels.map { dbLabel(it.coerceIn(min, max)) + if (short) "" else " dB" }, true)
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .drawBehind {
                            val inset = TrackInset.toPx()
                            val track = size.height - inset * 2
                            val step = size.width / heights.size
                            fun y(part: Float) = inset + track * (1f - part)
                            val zeroY = y(zero)

                            path.rewind()
                            path.moveTo(step / 2, y(heights[0].value))
                            for (i in 1 until heights.size) {
                                val x = step * (i + 0.5f)
                                // Level at every thumb, so the line never swings past a value.
                                path.cubicTo(x - step / 2, y(heights[i - 1].value), x - step / 2, y(heights[i].value), x, y(heights[i].value))
                            }
                            val area = Path().apply {
                                addPath(path)
                                lineTo(size.width - step / 2, zeroY)
                                lineTo(step / 2, zeroY)
                                close()
                            }
                            drawPath(area, fill)
                            for (i in heights.indices) {
                                val x = step * (i + 0.5f)
                                drawLine(groove, Offset(x, inset), Offset(x, inset + track), 3.dp.toPx(), StrokeCap.Round)
                            }
                            drawLine(groove, Offset(0f, zeroY), Offset(size.width, zeroY), 1.5.dp.toPx())
                            drawPath(path, tone, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                            for (i in heights.indices) {
                                val at = Offset(step * (i + 0.5f), y(heights[i].value))
                                if (held == i) drawCircle(tone.copy(alpha = 0.24f), ThumbRadius.toPx() * 1.9f, at)
                                drawCircle(tone, ThumbRadius.toPx(), at)
                            }
                        }
                ) {
                    freqs.forEachIndexed { i, hz ->
                        BandTarget(
                            hz = hz,
                            level = levels.getOrElse(i) { 0 }.coerceIn(min, max),
                            min = min,
                            max = max,
                            onHold = { held = if (it) i else -1 },
                            onLevel = { onLevel(i, it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Labels(freqs.map { freqLabel(it, short) }, false)
            }
        }
    }
}

/** The slider itself speaks both, so the printed labels stay out of a screen reader's way. */
@Composable
private fun Labels(texts: List<String>, strong: Boolean) {
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        texts.forEach {
            Text(
                it,
                color = if (strong) Ink else InkMuted,
                style = FrostType.time,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BandTarget(
    hz: Int,
    level: Int,
    min: Int,
    max: Int,
    onHold: (Boolean) -> Unit,
    onLevel: (Int) -> Unit,
    modifier: Modifier
) {
    val now by rememberUpdatedState(level)
    val hold by rememberUpdatedState(onHold)
    val send by rememberUpdatedState(onLevel)
    val haptics = LocalHapticFeedback.current

    fun set(raw: Float) {
        val next = snapLevel(raw, min, max)
        if (next == now) return
        if (next == 0) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        send(next)
    }

    Box(
        modifier
            .fillMaxSize()
            .semantics {
                contentDescription = freqSpoken(hz)
                stateDescription = dbSpoken(level)
                progressBarRangeInfo = ProgressBarRangeInfo(
                    level.toFloat(),
                    min.toFloat()..max.toFloat(),
                    ((max - min) / 100 - 1).coerceAtLeast(0)
                )
                setProgress { target ->
                    set(target)
                    true
                }
            }
            .pointerInput(min, max) {
                detectTapGestures { at ->
                    val inset = TrackInset.toPx()
                    set(max - (at.y - inset) / (size.height - inset * 2) * (max - min))
                }
            }
            .pointerInput(min, max) {
                // Moves by how far the finger went, so touching a thumb never makes it jump.
                var raw = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        raw = now.toFloat()
                        hold(true)
                    },
                    onDragEnd = { hold(false) },
                    onDragCancel = { hold(false) }
                ) { change, by ->
                    change.consume()
                    raw = (raw - by / (size.height - TrackInset.toPx() * 2) * (max - min))
                        .coerceIn(min.toFloat(), max.toFloat())
                    set(raw)
                }
            },
        contentAlignment = Alignment.Center
    ) { }
}
