package com.joebuildsthings.frost.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/**
 * The background of every screen. Frost and Night take a quiet wash from the playing cover
 * that fades out down the page; material themes keep their own surface.
 */
@Composable
fun Modifier.frostBackground(cover: Color?, reach: Float = 0.6f): Modifier {
    val p = LocalPalette.current
    if (p.material != Material.NONE) return this.materialBackground(p.material, p.bgTop)
    val wash by animateColorAsState(
        if (cover == null) p.bgTop else washOf(cover, p),
        tween(380),
        label = "wash"
    )
    return this.background(Brush.verticalGradient(0f to wash, reach to p.bgBottom, 1f to p.bgBottom))
}
