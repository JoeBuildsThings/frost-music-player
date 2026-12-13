package com.joebuildsthings.frost.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Surfaces the frosted glass can rest on, drawn in code: no image files, no licences.
 * [tones] are the darkest and lightest colours each texture paints with, so contrast can be
 * checked against the whole texture and not only its base colour.
 */
enum class Material(val tones: List<Color>) {
    NONE(emptyList()),
    WALNUT(listOf(Color(0xFF1E130C), Color(0xFF4A3424))),
    MAPLE(listOf(Color(0xFFCFAE7E), Color(0xFFF2E0BE))),
    LAWN(listOf(Color(0xFF94C778), Color(0xFFBFE3A8))),
    PITCH(listOf(Color(0xFF163F24), Color(0xFF2A6C41)))
}

private class TextureCache {
    var key: Any? = null
    var bitmap: ImageBitmap? = null
}

/** Half resolution is plenty for grain and grass. */
private const val TEXTURE_SCALE = 0.5f

/**
 * Paints [material] behind the content. The texture is rendered once per size into a bitmap
 * and reused on every frame, so scrolling over it costs nothing.
 */
@Composable
fun Modifier.materialBackground(material: Material, base: Color): Modifier {
    val cache = remember { TextureCache() }
    return this.drawBehind {
        val key = Triple(material, base, size)
        var bitmap = cache.bitmap
        if (bitmap == null || cache.key != key) {
            val w = (size.width * TEXTURE_SCALE).toInt().coerceAtLeast(1)
            val h = (size.height * TEXTURE_SCALE).toInt().coerceAtLeast(1)
            val image = ImageBitmap(w, h)
            val unit = density * TEXTURE_SCALE
            CanvasDrawScope().draw(this, layoutDirection, Canvas(image), Size(w.toFloat(), h.toFloat())) {
                paintMaterial(material, base, unit)
            }
            bitmap = image
            cache.bitmap = image
            cache.key = key
        }
        drawImage(
            bitmap,
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            filterQuality = FilterQuality.Low
        )
    }
}

internal fun DrawScope.paintMaterial(material: Material, base: Color, unit: Float) {
    drawRect(base)
    if (material == Material.NONE) return
    val rnd = Random(material.ordinal * 7919 + 17)
    val dark = material.tones[0]
    val light = material.tones[1]
    when (material) {
        Material.WALNUT, Material.MAPLE -> wood(rnd, dark, light, unit)
        Material.LAWN -> grass(rnd, dark, light, unit, chalk = false)
        Material.PITCH -> grass(rnd, dark, light, unit, chalk = true)
        Material.NONE -> Unit
    }
}

/** Boards of flowing grain: neighbouring lines share a slow wave, like real growth rings. */
private fun DrawScope.wood(rnd: Random, dark: Color, light: Color, u: Float) {
    val w = size.width
    val h = size.height
    val boards = 4
    val boardH = h / boards
    val path = Path()
    for (b in 0 until boards) {
        val top = b * boardH
        val amp = (4f + rnd.nextFloat() * 8f) * u
        val freq = (0.003f + rnd.nextFloat() * 0.004f) / u
        var phase = rnd.nextFloat() * 6f
        var y = top
        while (y < top + boardH) {
            val fine = (0.4f + rnd.nextFloat() * 1.2f) * u
            val fineFreq = (0.02f + rnd.nextFloat() * 0.03f) / u
            path.reset()
            var x = 0f
            path.moveTo(0f, y + amp * sin(phase))
            while (x < w) {
                x += 6f * u
                path.lineTo(x, y + amp * sin(x * freq + phase) + fine * sin(x * fineFreq + phase * 2f))
            }
            drawPath(
                path,
                color = if (rnd.nextFloat() < 0.55f) dark else light,
                alpha = 0.16f + rnd.nextFloat() * 0.34f,
                style = Stroke(width = (0.5f + rnd.nextFloat() * 1.4f) * u)
            )
            phase += 0.05f + rnd.nextFloat() * 0.04f
            y += (1.6f + rnd.nextFloat() * 2.6f) * u
        }
        if (b > 0) drawLine(dark, Offset(0f, top), Offset(w, top), strokeWidth = 1.5f * u, alpha = 0.7f)
    }
}

/** Mown stripes and short blades. The pitch adds chalk: touchline, halfway line, centre circle. */
private fun DrawScope.grass(rnd: Random, dark: Color, light: Color, u: Float, chalk: Boolean) {
    val w = size.width
    val h = size.height
    val bands = 8
    val bandH = h / bands
    for (b in 0 until bands) {
        drawRect(
            color = if (b % 2 == 0) light else dark,
            topLeft = Offset(0f, b * bandH),
            size = Size(w, bandH),
            alpha = if (b % 2 == 0) 0.32f else 0.22f
        )
    }
    val count = ((w * h) / (12f * u * u)).toInt().coerceIn(0, 16000)
    repeat(count) {
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h
        val len = (2f + rnd.nextFloat() * 4f) * u
        val angle = (-100.0 + rnd.nextDouble() * 20.0) * PI / 180.0
        drawLine(
            color = if (rnd.nextBoolean()) dark else light,
            start = Offset(x, y),
            end = Offset(x + (len * cos(angle)).toFloat(), y + (len * sin(angle)).toFloat()),
            strokeWidth = 0.8f * u,
            alpha = 0.4f
        )
    }
    if (chalk) {
        val inset = 14f * u
        val line = 2f * u
        val chalkColor = Color.White
        drawRect(chalkColor, Offset(inset, inset), Size(w - inset * 2, h - inset * 2), alpha = 0.5f, style = Stroke(line))
        drawLine(chalkColor, Offset(inset, h / 2f), Offset(w - inset, h / 2f), strokeWidth = line, alpha = 0.5f)
        drawCircle(chalkColor, radius = w * 0.22f, center = Offset(w / 2f, h / 2f), alpha = 0.5f, style = Stroke(line))
        drawCircle(chalkColor, radius = 3f * u, center = Offset(w / 2f, h / 2f), alpha = 0.6f)
    }
}
