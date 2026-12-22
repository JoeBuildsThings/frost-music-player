package com.joebuildsthings.frost.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import com.joebuildsthings.frost.data.ArtCache

/** Patches along each side of a cover. */
internal const val COVER_CELLS = 5

/** What the background needs from a cover: the average colour of each patch, row by row. */
class CoverColors(val cells: List<Color>)

/** The colours a cover lends to the frost behind the screens. */
object ArtPalette {

    private const val SAMPLE = 40

    private val cache = LruCache<Long, CoverColors>(64)

    /** Slow; call off the main thread. */
    fun colorsOf(context: Context, albumId: Long): CoverColors? {
        cache.get(albumId)?.let { return it }
        val art = ArtCache.load(context, albumId, 128) ?: return null
        val readable = if (Build.VERSION.SDK_INT >= 26 && art.config == Bitmap.Config.HARDWARE) {
            art.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else {
            art
        }
        val small = Bitmap.createScaledBitmap(readable, SAMPLE, SAMPLE, true)
        val px = IntArray(SAMPLE * SAMPLE)
        small.getPixels(px, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE)
        return CoverColors(cellsOf(px, SAMPLE)).also { cache.put(albumId, it) }
    }

    /**
     * Splits a square of [side] by [side] pixels into patches. Vivid pixels count for more, since a
     * plain average of a red and green patch is a brown that is not on the cover.
     */
    internal fun cellsOf(pixels: IntArray, side: Int): List<Color> {
        val step = side / COVER_CELLS
        return List(COVER_CELLS * COVER_CELLS) { cell ->
            val left = cell % COVER_CELLS * step
            val top = cell / COVER_CELLS * step
            var r = 0f
            var g = 0f
            var b = 0f
            var total = 0f
            for (y in top until top + step) for (x in left until left + step) {
                val c = Color(pixels[y * side + x])
                val weight = 0.1f + maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue)
                r += c.red * weight
                g += c.green * weight
                b += c.blue * weight
                total += weight
            }
            Color(r / total, g / total, b / total)
        }
    }
}
