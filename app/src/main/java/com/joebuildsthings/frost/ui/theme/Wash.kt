package com.joebuildsthings.frost.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.pow

/**
 * The cover's colour, cooled down until it is only a hint. A cover can be neon green; the
 * screen behind a list of songs must not be. Lightness is solved for, not guessed, so every
 * hue ends up equally bright and text keeps its contrast (see WashTest).
 */
internal fun washOf(cover: Color, p: FrostPalette): Color {
    val max = maxOf(cover.red, cover.green, cover.blue)
    val min = minOf(cover.red, cover.green, cover.blue)
    val chroma = max - min
    val lightness = (max + min) / 2f
    val saturation = if (chroma < 0.02f) 0f else chroma / (1f - abs(2f * lightness - 1f)).coerceAtLeast(0.01f)
    val hue = when {
        chroma < 0.02f -> 0f
        max == cover.red -> ((cover.green - cover.blue) / chroma).mod(6f) * 60f
        max == cover.green -> ((cover.blue - cover.red) / chroma + 2f) * 60f
        else -> ((cover.red - cover.green) / chroma + 4f) * 60f
    }
    val s = saturation.coerceIn(0f, 1f) * if (p.dark) 0.48f else 0.80f
    val target = if (p.dark) 0.0105f else 0.815f
    var low = 0f
    var high = 1f
    repeat(14) {
        val mid = (low + high) / 2f
        if (luminanceOf(Color.hsl(hue, s, mid)) < target) low = mid else high = mid
    }
    return Color.hsl(hue, s, (low + high) / 2f)
}

private fun luminanceOf(c: Color): Float {
    fun line(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * line(c.red) + 0.7152f * line(c.green) + 0.0722f * line(c.blue)
}

/** A cover seen through ice: a few large soft patches, each cooled down by [washOf]. */
internal const val FROST_CELLS = 5

internal fun frostOf(cells: List<Color>, p: FrostPalette): ImageBitmap {
    val px = IntArray(FROST_CELLS * FROST_CELLS) { washOf(cells[it], p).toArgb() }
    return Bitmap.createBitmap(px, FROST_CELLS, FROST_CELLS, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * The background of every screen. Frost and Night show the playing cover as if through thick
 * ice, fading out down the page at [reach]; 1 or more fills the screen, for the player. Material
 * themes keep their own surface.
 */
@Composable
fun Modifier.frostBackground(cover: CoverColors?, reach: Float = 0.6f): Modifier {
    val p = LocalPalette.current
    if (p.material != Material.NONE) return this.materialBackground(p.material, p.bgTop)
    val frost = remember(cover, p) { cover?.let { frostOf(it.cells, p) } }
    val fade = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(frost) }
    var before by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(frost) {
        if (frost === shown) return@LaunchedEffect
        before = shown
        shown = frost
        fade.snapTo(0f)
        fade.animateTo(1f, tween(380))
        before = null
    }
    return this.drawBehind {
        drawRect(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
        // Scaling a handful of cells up with filtering is the blur: it costs nothing per frame
        // and works on every Android version. The outer half cells are pushed off screen.
        fun pane(image: ImageBitmap, alpha: Float) = drawImage(
            image,
            dstOffset = IntOffset((-size.width * 0.12f).toInt(), (-size.height * 0.12f).toInt()),
            dstSize = IntSize((size.width * 1.24f).toInt(), (size.height * 1.24f).toInt()),
            alpha = alpha,
            filterQuality = FilterQuality.Low
        )
        before?.let { pane(it, 1f) }
        shown?.let { pane(it, fade.value) }
        if (reach < 1f) {
            drawRect(Brush.verticalGradient(0f to p.bgBottom.copy(alpha = 0f), reach to p.bgBottom, 1f to p.bgBottom))
        }
    }
}
