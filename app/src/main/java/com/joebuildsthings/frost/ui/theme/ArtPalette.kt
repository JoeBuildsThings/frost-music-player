package com.joebuildsthings.frost.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.Color
import com.joebuildsthings.frost.data.ArtCache

/** The one colour a cover is remembered by, for the wash behind the screens. */
object ArtPalette {

    private const val SAMPLE = 24
    private const val HUES = 24

    private val cache = HashMap<Long, Color>()

    /** Slow; call off the main thread. */
    fun colorOf(context: Context, albumId: Long): Color? {
        synchronized(cache) { cache[albumId]?.let { return it } }
        val art = ArtCache.load(context, albumId, 128) ?: return null
        val readable = if (Build.VERSION.SDK_INT >= 26 && art.config == Bitmap.Config.HARDWARE) {
            art.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else {
            art
        }
        val small = Bitmap.createScaledBitmap(readable, SAMPLE, SAMPLE, true)
        val px = IntArray(SAMPLE * SAMPLE)
        small.getPixels(px, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE)
        val color = Color(dominant(px))
        synchronized(cache) { cache[albumId] = color }
        return color
    }

    /**
     * The most common vivid hue, or the plain average when the cover is mostly grey. Averaging
     * everything would turn a red and green cover brown, a colour that is not on it.
     */
    internal fun dominant(pixels: IntArray): Int {
        val weight = FloatArray(HUES)
        val sums = Array(HUES) { FloatArray(3) }
        val all = FloatArray(3)
        var vivid = 0f
        for (c in pixels) {
            val r = (c shr 16 and 0xFF) / 255f
            val g = (c shr 8 and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            all[0] += r
            all[1] += g
            all[2] += b
            val max = maxOf(r, g, b)
            val chroma = max - minOf(r, g, b)
            if (chroma < 0.12f) continue
            val hue = when (max) {
                r -> ((g - b) / chroma).mod(6f)
                g -> (b - r) / chroma + 2f
                else -> (r - g) / chroma + 4f
            } / 6f
            val bin = (hue * HUES).toInt().coerceIn(0, HUES - 1)
            weight[bin] += chroma
            vivid += chroma
            sums[bin][0] += r * chroma
            sums[bin][1] += g * chroma
            sums[bin][2] += b * chroma
        }
        val n = pixels.size.coerceAtLeast(1)
        if (vivid / n < 0.04f) return pack(all[0] / n, all[1] / n, all[2] / n)
        val best = weight.indices.maxBy { weight[it] }
        val w = weight[best]
        return pack(sums[best][0] / w, sums[best][1] / w, sums[best][2] / w)
    }

    private fun pack(r: Float, g: Float, b: Float): Int =
        (0xFF shl 24) or ((r * 255f).toInt() shl 16) or ((g * 255f).toInt() shl 8) or (b * 255f).toInt()
}
