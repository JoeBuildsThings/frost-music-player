package com.joebuildsthings.frost.ui.player

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import com.joebuildsthings.frost.ui.theme.FrostPalette
import com.joebuildsthings.frost.ui.theme.Material

/** One control made of glass. The control reports where it is; the surface draws the glass. */
@Stable
class GlassSpot(val group: String? = null, val leastVeil: Float = 0f) {
    internal var coordinates by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
    internal var veil: State<Float> = mutableFloatStateOf(0.3f)
    internal var whiteness: State<Float> = mutableFloatStateOf(1f)
    internal var swell: State<Float> = mutableFloatStateOf(0f)
}

class PlacedGlass(val rect: Rect, val veil: Float, val whiteness: Float)

/** Everything one frame needs, in pixels. */
class ThawFrame(
    val width: Float,
    val height: Float,
    val dp: Float,
    val edge: Float,
    val top: Float,
    val bottom: Float,
    val frostVeil: Float,
    val milk: Color,
    val glass: List<PlacedGlass>
) {
    val coverSide = ThawMath.coverSide(width, bottom - top)

    fun coverMatrix(bitmap: Bitmap) = Matrix().apply {
        val scale = coverSide / bitmap.width
        setScale(scale, scale)
        postTranslate((width - coverSide) / 2f, top)
    }

    fun noiseMatrix() = Matrix().apply { setScale(dp * 0.55f, dp * 0.55f) }
}

/** Shared by the surface and the controls lying on it. */
@Stable
class ThawState {
    internal var coordinates by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
    internal val spots = mutableStateListOf<GlassSpot>()

    var cover by mutableStateOf<CoverArt?>(null)
    var milk by mutableStateOf(Color.White)
    var iceVeil by mutableFloatStateOf(ThawMath.FROST_VEIL)
    var dp by mutableFloatStateOf(1f)

    /** How much of the song has thawed, 0..1. */
    var played by mutableFloatStateOf(0f)

    /** 1 shows the cover, 0 freezes the whole screen so lyrics and the queue can be read. */
    var open by mutableFloatStateOf(1f)
    var top by mutableFloatStateOf(0f)
    var bottom by mutableFloatStateOf(0f)

    private fun edge(width: Float) = ThawMath.mix(-40f * dp, width * played, open)

    private fun frostVeil() = ThawMath.mix(ThawMath.TEXT_VEIL, iceVeil, open)

    internal fun rectOf(spot: GlassSpot): Rect? {
        val surface = coordinates?.takeIf { it.isAttached } ?: return null
        val own = spot.coordinates?.takeIf { it.isAttached } ?: return null
        return surface.localBoundingBoxOf(own, clipBounds = false)
    }

    internal fun frame(width: Float, height: Float) = ThawFrame(
        width = width,
        height = height,
        dp = dp,
        edge = edge(width),
        top = top,
        bottom = if (bottom > 0f) bottom else height * 0.72f,
        frostVeil = frostVeil(),
        milk = milk,
        glass = spots.mapNotNull { spot ->
            rectOf(spot)?.let {
                PlacedGlass(it.inflate(spot.swell.value * 3f * dp), spot.veil.value, spot.whiteness.value)
            }
        }
    )

    /** The tint for a control, sharing its ink with the rest of its group. */
    internal fun lookOf(spot: GlassSpot): GlassLook {
        val own = needsOf(spot)
        val group = if (spot.group == null) listOf(own) else spots.filter { it.group == spot.group }.map { needsOf(it) }
        val dark = ThawMath.darkInkFor(group.ifEmpty { listOf(own) })
        return GlassLook(dark, maxOf(if (dark) own.darkInk else own.lightInk, spot.leastVeil))
    }

    /** Reads what lies under a control, on both sides of the ice edge. */
    private fun needsOf(spot: GlassSpot): GlassNeeds {
        val milkGrey = ThawMath.greyOf(milk.red, milk.green, milk.blue)
        val art = cover
        val size = coordinates?.takeIf { it.isAttached }?.size
        val rect = rectOf(spot)
        if (art == null || size == null || rect == null) return ThawMath.needs(milkGrey, milkGrey)
        val width = size.width.toFloat()
        val side = ThawMath.coverSide(width, bottom - top)
        if (side <= 0f) return ThawMath.needs(milkGrey, milkGrey)
        val edge = edge(width)
        val veil = frostVeil()
        var darkest = 1f
        var lightest = 0f
        for (row in 0..2) {
            for (column in 0..2) {
                val x = rect.left + rect.width * (0.25f + 0.25f * column)
                val y = rect.top + rect.height * (0.25f + 0.25f * row)
                val u = ThawMath.mirror(x - (width - side) / 2f, side) / side
                val v = ThawMath.mirror(y - top, side) / side
                val grey = art.greyAt(u, v)
                val seen = if (x < edge && y < bottom) grey else ThawMath.mix(grey, milkGrey, veil)
                if (seen < darkest) darkest = seen
                if (seen > lightest) lightest = seen
            }
        }
        // Crystals reach a little way out from the edge, and only where something has thawed.
        val reach = 6f * dp
        val onIce = edge > rect.left - reach && rect.top < bottom && rect.bottom > top &&
            (edge < rect.right + reach || bottom < rect.bottom + reach || top > rect.top - reach)
        if (onIce) lightest = maxOf(lightest, ThawMath.ICE_GREY)
        return ThawMath.needs(darkest, lightest)
    }
}

/** The colour of the ice: white on Frost, deep blue on Night, the surface itself on materials. */
fun milkFor(p: FrostPalette): Color = when {
    p.material != Material.NONE -> p.bgTop
    p.dark -> Color(0xFF0B1220)
    else -> Color(0xFFF1F9FD)
}

/** The favorite heart is red, the one warm mark on the ice. */
fun heartFor(p: FrostPalette): Color = if (p.dark) Color(0xFFFF939C) else Color(0xFFB4182F)

fun Modifier.glassSpot(spot: GlassSpot): Modifier = onGloballyPositioned { spot.coordinates = it }

@Composable
fun RegisterGlass(state: ThawState, spot: GlassSpot) {
    DisposableEffect(state, spot) {
        state.spots.add(spot)
        onDispose { state.spots.remove(spot) }
    }
}

@Composable
fun ThawSurface(state: ThawState, cover: CoverArt, modifier: Modifier = Modifier) {
    val glass = remember(cover) { if (Build.VERSION.SDK_INT >= 33) ThawShader.create(cover) else null }
    if (Build.VERSION.SDK_INT >= 33 && glass != null) {
        val paint = remember(cover) { Paint() }
        Canvas(modifier) {
            glass.update(state.frame(size.width, size.height), cover)
            paint.shader = glass.shader
            drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
        }
    } else {
        val painter = remember(cover) { FlatThaw(cover) }
        Canvas(modifier) {
            val frame = state.frame(size.width, size.height)
            drawIntoCanvas { painter.draw(it.nativeCanvas, frame) }
        }
    }
}

/**
 * Android 12 and older cannot bend pixels, nor can a phone whose graphics driver refuses the
 * shader, so the controls there are pieces of frosted ice:
 * the blurred cover shows through them instead of a refracted one.
 */
private class FlatThaw(private val cover: CoverArt) {

    private val art = BitmapShader(cover.sharp, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
    private val soft = BitmapShader(cover.soft, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clear = Path()
    private val box = RectF()

    fun draw(canvas: android.graphics.Canvas, f: ThawFrame) {
        art.setLocalMatrix(f.coverMatrix(cover.sharp))
        soft.setLocalMatrix(f.coverMatrix(cover.soft))
        val milk = f.milk.toArgb()

        fill(soft)
        canvas.drawRect(0f, 0f, f.width, f.height, paint)
        fill(milk, f.frostVeil)
        canvas.drawRect(0f, 0f, f.width, f.height, paint)
        // Two veils stack to exactly the one that text needs.
        val rest = 1f - (1f - ThawMath.TEXT_VEIL) / (1f - f.frostVeil).coerceAtLeast(0.001f)
        if (rest > 0f) {
            fill(milk, rest)
            canvas.drawRect(0f, f.bottom + 16f * f.dp, f.width, f.height, paint)
        }

        if (f.edge > 0f) {
            outline(f)
            fill(art)
            canvas.drawPath(clear, paint)
            line.color = android.graphics.Color.WHITE
            line.strokeWidth = 2f * f.dp
            canvas.drawPath(clear, line)
            crystals(canvas, f)
        }

        for (g in f.glass) {
            box.set(g.rect.left, g.rect.top, g.rect.right, g.rect.bottom)
            val r = minOf(box.width(), box.height()) / 2f
            fill(0xFF0B2230.toInt(), 0.14f)
            box.offset(0f, 3f * f.dp)
            canvas.drawRoundRect(box, r, r, paint)
            box.offset(0f, -3f * f.dp)
            fill(soft)
            canvas.drawRoundRect(box, r, r, paint)
            val tint = if (g.whiteness >= 0.5f) android.graphics.Color.WHITE else 0xFF0B2230.toInt()
            fill(tint, maxOf(g.veil, ThawMath.FLAT_VEIL))
            canvas.drawRoundRect(box, r, r, paint)
            line.color = 0xB3FFFFFF.toInt()
            line.strokeWidth = f.dp
            canvas.drawRoundRect(box, r, r, line)
        }
    }

    private fun fill(shader: Shader) {
        paint.shader = shader
        paint.color = android.graphics.Color.BLACK
    }

    private fun fill(color: Int, alpha: Float) {
        paint.shader = null
        paint.color = color
        paint.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
    }

    private fun bend(a: Float, lane: Int, f: ThawFrame): Float =
        (FrostNoise.bend((a / (f.dp * 0.55f)).toInt(), lane) - 0.5f) * 16f * f.dp

    private fun outline(f: ThawFrame) {
        val step = 2f * f.dp
        val past = -20f * f.dp
        clear.rewind()
        clear.moveTo(past, f.top)
        var x = past
        while (x < f.edge) {
            clear.lineTo(x, f.top + bend(x, 40, f))
            x += step
        }
        var y = f.top
        while (y < f.bottom) {
            clear.lineTo(f.edge + bend(y, 120, f), y)
            y += step
        }
        x = f.edge
        while (x > past) {
            clear.lineTo(x, f.bottom + bend(x, 200, f))
            x -= step
        }
        clear.close()
    }

    private fun crystals(canvas: android.graphics.Canvas, f: ThawFrame) {
        fill(android.graphics.Color.WHITE, 0.85f)
        val step = 3f * f.dp
        fun flake(along: Float, lane: Int, place: (Float) -> Unit) {
            val n = FrostNoise.crystal((along / f.dp).toInt() * 3, lane)
            if (n > 0.52f) place((n - 0.75f) * 34f * f.dp)
        }
        var y = f.top
        while (y < f.bottom) {
            flake(y, 60) { canvas.drawCircle(f.edge + bend(y, 120, f) + it, y, (0.8f + (y % 5f) / 4f) * f.dp, paint) }
            y += step
        }
        var x = 0f
        while (x < f.edge) {
            flake(x, 160) { canvas.drawCircle(x, f.bottom + bend(x, 200, f) + it, (0.8f + (x % 5f) / 4f) * f.dp, paint) }
            x += step
        }
    }
}
