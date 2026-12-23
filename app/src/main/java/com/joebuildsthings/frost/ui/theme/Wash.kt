package com.joebuildsthings.frost.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.random.Random

/** The frost is worked out this small once per cover. Scaled up with filtering, that is the blur. */
internal const val FROST_WIDE = 18
internal const val FROST_TALL = 36

/** How bright the frost must stay on light themes, and may get on dark ones, for text to read on it. */
internal const val LIGHT_FLOOR = 0.57f
internal const val DARK_CEILING = 0.052f

/** The frost behind the page, for anything that lies over it in a window of its own. Null on material themes. */
val LocalFrost = compositionLocalOf<ImageBitmap?> { null }

private fun toLinear(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
private fun toGamma(v: Float) = if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1f / 2.4f) - 0.055f

/** Brings a colour just inside the limit its theme can carry, by adding light or taking it away. */
internal fun readable(c: Color, p: FrostPalette): Color {
    val r = toLinear(c.red)
    val g = toLinear(c.green)
    val b = toLinear(c.blue)
    val light = 0.2126f * r + 0.7152f * g + 0.0722f * b
    if (p.dark) {
        if (light <= DARK_CEILING) return c
        val k = DARK_CEILING / light
        return Color(toGamma(r * k), toGamma(g * k), toGamma(b * k))
    }
    if (light >= LIGHT_FLOOR) return c
    val t = (LIGHT_FLOOR - light) / (1f - light)
    return Color(toGamma(r + (1f - r) * t), toGamma(g + (1f - g) * t), toGamma(b + (1f - b) * t))
}

private fun vivid(c: Color) = maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue)

/** Hue in degrees. Only means something for a colour that has one. */
private fun hueOf(c: Color): Float {
    val max = maxOf(c.red, c.green, c.blue)
    val chroma = vivid(c).coerceAtLeast(0.001f)
    return when (max) {
        c.red -> ((c.green - c.blue) / chroma).mod(6f) * 60f
        c.green -> ((c.blue - c.red) / chroma + 2f) * 60f
        else -> ((c.red - c.green) / chroma + 4f) * 60f
    }
}

/** A cover colour as light through ice: its hue, never its full force. A neon cover must not flood the app. */
internal fun iced(c: Color, p: FrostPalette): Color {
    val max = maxOf(c.red, c.green, c.blue)
    val saturation = if (max <= 0f) 0f else vivid(c) / max
    val lit = Color.hsl(hueOf(c), (saturation * 0.95f).coerceIn(0f, if (p.dark) 0.62f else 0.72f), if (p.dark) 0.34f else 0.70f)
    return lerp(lit, p.blobSky, if (p.dark) 0.10f else 0.16f)
}

/**
 * The two colours a cover is known by: the hue that fills most of it, and the next one far enough
 * from the first. Counted over the whole cover, so one bright patch cannot outvote the rest. Null
 * for a cover without colour, which leaves the frost its own.
 */
internal fun leading(cells: List<Color>): Pair<Color, Color>? {
    val hues = cells.filter { vivid(it) > 0.10f }
    fun weight(near: Color) = hues.filter { apart(it, near) <= SAME_HUE }.map(::vivid).sum()
    val ranked = hues.sortedByDescending { weight(it) + vivid(it) * 0.01f }
    val first = ranked.firstOrNull() ?: return null
    // A hint of another colour is not a second colour.
    val other = ranked.firstOrNull { apart(it, first) > SAME_HUE && weight(it) > weight(first) * 0.2f }
    return first to (other ?: first)
}

private const val SAME_HUE = 38f

private fun apart(a: Color, b: Color): Float = abs(hueOf(a) - hueOf(b)).let { minOf(it, 360f - it) }

private class Glow(val color: Color, val x: Float, val y: Float, val reach: Float)

/**
 * Four large glows over cold light, the look Frost began with. Two take the colours of the cover
 * and two stay ice blue, so it is always Frost and still belongs to the song.
 */
internal fun frostColors(cells: List<Color>?, p: FrostPalette): List<Color> {
    val lead = cells?.let(::leading)
    val one = lead?.let { iced(it.first, p) } ?: p.blobMint
    val two = lead?.let { iced(it.second, p) } ?: p.blobPeach
    val glows = listOf(
        Glow(p.blobBlue, 0.02f, 0.02f, 0.52f),
        Glow(one, 1.02f, 0.30f, 0.62f),
        Glow(two, 0.00f, 0.66f, 0.58f),
        Glow(p.blobSky, 0.95f, 1.00f, 0.52f)
    )
    return List(FROST_WIDE * FROST_TALL) { i ->
        val x = (i % FROST_WIDE) / (FROST_WIDE - 1f)
        val y = (i / FROST_WIDE) / (FROST_TALL - 1f)
        var c = lerp(p.bgTop, p.bgBottom, y)
        for (glow in glows) {
            val dx = x - glow.x
            // A phone is about twice as tall as it is wide, and the glows are round.
            val dy = (y - glow.y) * 2f
            c = lerp(c, glow.color, 0.92f * exp(-(dx * dx + dy * dy) / (glow.reach * glow.reach)))
        }
        readable(c, p)
    }
}

internal fun frostImage(cells: List<Color>?, p: FrostPalette): ImageBitmap {
    val px = frostColors(cells, p).map { it.toArgb() }.toIntArray()
    return Bitmap.createBitmap(px, FROST_WIDE, FROST_TALL, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
fun rememberFrost(cover: CoverColors?): ImageBitmap? {
    val p = LocalPalette.current
    return remember(cover, p) { if (p.material == Material.NONE) frostImage(cover?.cells, p) else null }
}

private const val GRAIN = 96

/** The fine grain of frosted glass. One small tile, made once. It also hides the bands of a soft gradient. */
private val grain: ShaderBrush by lazy {
    val random = Random(7)
    val px = IntArray(GRAIN * GRAIN) {
        val strength = random.nextInt(0, 15)
        Color(if (random.nextBoolean()) 0xFFFFFFFF else 0xFF0E1726).copy(alpha = strength / 255f).toArgb()
    }
    val tile = Bitmap.createBitmap(px, GRAIN, GRAIN, Bitmap.Config.ARGB_8888).asImageBitmap()
    ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
}

internal fun DrawScope.drawFrost(image: ImageBitmap, alpha: Float = 1f) = drawImage(
    image,
    dstSize = IntSize(size.width.toInt() + 1, size.height.toInt() + 1),
    alpha = alpha,
    filterQuality = FilterQuality.Low
)

internal fun DrawScope.drawGrain() = drawRect(grain)

/** Behind every screen. Material themes keep their own surface. [frost] comes from [rememberFrost]. */
@Composable
fun Modifier.frostBackground(frost: ImageBitmap?): Modifier {
    val p = LocalPalette.current
    if (p.material != Material.NONE) return this.materialBackground(p.material, p.bgTop)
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
        drawRect(p.bgTop)
        before?.let { drawFrost(it) }
        shown?.let { drawFrost(it, fade.value) }
        drawGrain()
    }
}

/** The colour of a tile that stands in for a missing cover: told by its name, so it never changes. */
internal fun tileColor(name: String, p: FrostPalette): Color {
    val hue = (name.trim().lowercase().hashCode() and 0x7FFFFFFF) % 360
    return readable(iced(Color.hsl(hue.toFloat(), 0.8f, 0.5f), p), p)
}
