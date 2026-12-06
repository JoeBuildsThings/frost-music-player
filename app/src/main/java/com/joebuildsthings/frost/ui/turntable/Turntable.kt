package com.joebuildsthings.frost.ui.turntable

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.ui.Art
import com.joebuildsthings.frost.ui.theme.LocalPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

private val Ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** 33 1/3 rpm in degrees per second, with spin up and coast down times from real decks. */
private const val SPIN_DPS = 200f
private const val SPIN_UP_S = 0.7f
private const val SPIN_DOWN_S = 1.4f

/**
 * The Now Playing record player. The album sleeve stays put; on play the record slides out of it,
 * spins up, and the tonearm drops onto the groove and walks inward with the song. On pause the
 * arm lifts, the platter coasts down and the record slides back in. A new song swaps the sleeve.
 * Requests are handled one at a time, so quick taps never leave the arm half way.
 */
@Composable
fun Turntable(
    track: Track?,
    playing: Boolean,
    fraction: Float,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val dark = LocalPalette.current.dark
    val trackState = rememberUpdatedState(track)
    val playingState = rememberUpdatedState(playing)
    val fractionState = rememberUpdatedState(fraction)

    var shown by remember { mutableStateOf<Track?>(null) }
    val slide = remember { Animatable(0f) }
    val deck = remember { Animatable(0f) }
    var angle by remember { mutableFloatStateOf(0f) }
    var arm by remember { mutableFloatStateOf(0f) }
    var spinOn by remember { mutableStateOf(false) }
    var needleDown by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = if (playing) "Pause" else "Play",
                role = Role.Button
            ) { onToggle() }
    ) {
        val w = constraints.maxWidth.toFloat()
        val u = w / 364f
        val density = LocalDensity.current
        val sleeve = 232f * u
        val sleeveTop = 32f * u
        val disc = 224f * u
        val discLeft = 4f * u
        val discTop = sleeveTop + 4f * u
        val shift = 124f * u
        val pivotX = 360f * u
        val pivotY = sleeveTop - 8f * u
        val armLen = 196f * u
        val centerX = discLeft + disc / 2f + shift
        val centerY = discTop + disc / 2f
        val outer = disc * 0.473f
        val inner = disc * 0.241f
        val labelD = disc * 0.357f
        val stageH = sleeveTop + sleeve + 24f * u

        // Platter and arm physics, one frame loop that sleeps while nothing moves.
        LaunchedEffect(w) {
            var vel = 0f
            var last = 0L
            while (true) {
                if (!spinOn && vel == 0f && !needleDown && abs(arm) < 0.05f) {
                    arm = 0f
                    snapshotFlow { spinOn || needleDown }.first { it }
                    last = 0L
                }
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                    last = now
                    val target = if (spinOn && !reduceMotion) SPIN_DPS else 0f
                    vel = if (target > vel) minOf(target, vel + SPIN_DPS / SPIN_UP_S * dt)
                    else maxOf(target, vel - SPIN_DPS / SPIN_DOWN_S * dt)
                    angle = (angle + vel * dt) % 360f
                    val armTarget = if (needleDown) TonearmGeometry.angleFor(
                        pivotX, pivotY, armLen, centerX, centerY,
                        TonearmGeometry.grooveRadius(outer, inner, fractionState.value)
                    ) else 0f
                    arm += (armTarget - arm) * (1f - exp(-dt * 7f))
                }
            }
        }

        // Choreography: reacts to (song, playing) one request at a time.
        LaunchedEffect(Unit) {
            snapshotFlow { trackState.value?.id to playingState.value }.conflate().collect { (id, isPlaying) ->
                val current = trackState.value
                if (shown == null || id != shown?.id) {
                    if (shown != null) {
                        val wasOut = slide.value > 0.01f
                        needleDown = false
                        if (wasOut) delay(300)
                        slide.animateTo(0f, tween(if (wasOut) 360 else 0, easing = Ease))
                        deck.animateTo(-1.2f, tween(340, easing = Ease))
                        shown = current
                        angle = (angle + 137f) % 360f
                        deck.snapTo(1.2f)
                        deck.animateTo(0f, tween(420, easing = Ease))
                    } else {
                        shown = current
                    }
                }
                if (isPlaying && current != null) {
                    spinOn = true
                    slide.animateTo(1f, tween(520, easing = Ease))
                    needleDown = true
                    delay(380)
                } else {
                    if (needleDown) {
                        needleDown = false
                        delay(360)
                    }
                    spinOn = false
                    if (slide.value > 0.01f) {
                        delay(900)
                        slide.animateTo(0f, tween(520, easing = Ease))
                    }
                }
            }
        }

        val raised = if (dark) Color(0xFF1A1E28) else Color(0xFFE3E7EE)
        val hairline = if (dark) Color(0x1FEEF0F5) else Color(0x1F111827)
        val metal = Color(0xFFC3C8D1)
        val metalBrush = Brush.horizontalGradient(listOf(Color(0xFF8E939D), Color(0xFFD9DDE4), Color(0xFF8E939D)))

        Box(Modifier.fillMaxWidth().height(with(density) { stageH.toDp() })) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = deck.value * w
                        alpha = 1f - abs(deck.value).coerceIn(0f, 1f)
                    }
            ) {
                // The record, behind the sleeve. Only its layer rotates, nothing recomposes per frame.
                Box(
                    Modifier
                        .offset { IntOffset((discLeft + slide.value * shift).roundToInt(), discTop.roundToInt()) }
                        .size(with(density) { disc.toDp() })
                        .shadow(10.dp, CircleShape)
                        .graphicsLayer { rotationZ = angle }
                        .drawWithCache {
                            val r = size.minDimension / 2f
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val labelR = labelD / 2f
                            onDrawBehind {
                                drawCircle(Color(0xFF121317), r, c)
                                var gr = labelR + 6f
                                var i = 0
                                while (gr < r - 3f) {
                                    drawCircle(if (i % 2 == 0) Color(0xFF17181D) else Color(0xFF101115), gr, c, style = Stroke(1.2f))
                                    gr += 2.2f
                                    i++
                                }
                                drawCircle(Color.White.copy(alpha = 0.06f), r - 0.5f, c, style = Stroke(1f))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val s = shown
                    if (s != null) {
                        Art(s.albumId, 256, Modifier.size(with(density) { labelD.toDp() }), with(density) { (labelD / 2f).toDp() })
                    }
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF0B0D14)))
                }
                // Fixed sheen: light off the grooves does not turn with the record.
                Canvas(
                    Modifier
                        .offset { IntOffset((discLeft + slide.value * shift).roundToInt(), discTop.roundToInt()) }
                        .size(with(density) { disc.toDp() })
                ) {
                    val r = size.minDimension / 2f
                    val labelR = labelD / 2f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        brush = Brush.sweepGradient(
                            0f to Color.Transparent,
                            0.05f to Color.White.copy(alpha = 0.10f),
                            0.13f to Color.Transparent,
                            0.5f to Color.Transparent,
                            0.555f to Color.White.copy(alpha = 0.07f),
                            0.63f to Color.Transparent,
                            1f to Color.Transparent,
                            center = c
                        ),
                        radius = (r + labelR) / 2f,
                        center = c,
                        style = Stroke(r - labelR)
                    )
                }
                // The sleeve, in front.
                val s = shown
                Box(
                    Modifier
                        .offset { IntOffset(0, sleeveTop.roundToInt()) }
                        .size(with(density) { sleeve.toDp() })
                        .shadow(12.dp, RoundedCornerShape(4.dp))
                ) {
                    if (s != null) Art(s.albumId, 720, Modifier.fillMaxSize(), 4.dp, 40.dp)
                    else Box(Modifier.fillMaxSize().background(raised))
                }
            }

            // Tonearm on its base, drawn over everything.
            Canvas(Modifier.fillMaxSize()) {
                val pivot = Offset(pivotX, pivotY)
                drawCircle(raised, 18f * u, pivot)
                drawCircle(hairline, 18f * u, pivot, style = Stroke(1f))
                rotate(arm, pivot) {
                    drawRoundRect(Color.Black.copy(alpha = 0.3f), Offset(pivotX + 1f * u, pivotY + 23f * u), Size(4f * u, 184f * u), CornerRadius(2f * u))
                    drawRoundRect(metal, Offset(pivotX - 7f * u, pivotY - 28f * u), Size(14f * u, 20f * u), CornerRadius(3f * u))
                    drawRoundRect(metalBrush, Offset(pivotX - 2f * u, pivotY), Size(4f * u, 184f * u), CornerRadius(2f * u))
                    rotate(18f, Offset(pivotX, pivotY + 184f * u)) {
                        drawRoundRect(metal, Offset(pivotX - 6f * u, pivotY + 178f * u), Size(12f * u, 22f * u), CornerRadius(2f * u))
                        drawRoundRect(Color(0xFF2A2E38), Offset(pivotX - 4f * u, pivotY + 196f * u), Size(8f * u, 6f * u), CornerRadius(1f * u))
                    }
                }
                drawCircle(metal, 9f * u, pivot)
                drawCircle(raised, 3.5f * u, pivot)
            }
        }
    }
}
