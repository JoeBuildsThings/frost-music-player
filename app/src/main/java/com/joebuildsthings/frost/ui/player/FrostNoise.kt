package com.joebuildsthings.frost.ui.player

import android.graphics.Bitmap
import java.util.Random

/**
 * One small tile of noise that repeats without seams. Red bends the ice edge, green is the
 * grain of the frost and blue decides where crystals sit.
 */
object FrostNoise {

    const val SIZE = 512

    private val red: FloatArray by lazy { fractal(16, 4, 11L) }
    private val green: FloatArray by lazy { fractal(256, 2, 23L) }
    private val blue: FloatArray by lazy { fractal(48, 3, 37L) }

    val bitmap: Bitmap by lazy {
        val px = IntArray(SIZE * SIZE) {
            (0xFF shl 24) or
                ((red[it] * 255f).toInt() shl 16) or
                ((green[it] * 255f).toInt() shl 8) or
                (blue[it] * 255f).toInt()
        }
        Bitmap.createBitmap(px, SIZE, SIZE, Bitmap.Config.ARGB_8888)
    }

    fun bend(x: Int, y: Int): Float = red[wrap(y) * SIZE + wrap(x)]

    fun crystal(x: Int, y: Int): Float = blue[wrap(y) * SIZE + wrap(x)]

    private fun wrap(v: Int) = ((v % SIZE) + SIZE) % SIZE

    private fun fractal(cells: Int, octaves: Int, seed: Long): FloatArray {
        val out = FloatArray(SIZE * SIZE)
        var n = cells
        var weight = 1f
        repeat(octaves) { octave ->
            val random = Random(seed + octave)
            val lattice = FloatArray(n * n) { random.nextFloat() }
            for (y in 0 until SIZE) {
                for (x in 0 until SIZE) {
                    val fx = x.toFloat() * n / SIZE
                    val fy = y.toFloat() * n / SIZE
                    val x0 = fx.toInt()
                    val y0 = fy.toInt()
                    val tx = ease(fx - x0)
                    val ty = ease(fy - y0)
                    val x1 = (x0 + 1) % n
                    val y1 = (y0 + 1) % n
                    val top = lattice[y0 * n + x0] * (1 - tx) + lattice[y0 * n + x1] * tx
                    val bottom = lattice[y1 * n + x0] * (1 - tx) + lattice[y1 * n + x1] * tx
                    out[y * SIZE + x] += weight * (top * (1 - ty) + bottom * ty)
                }
            }
            n = minOf(n * 2, SIZE)
            weight *= 0.55f
        }
        var low = Float.MAX_VALUE
        var high = -Float.MAX_VALUE
        for (v in out) {
            if (v < low) low = v
            if (v > high) high = v
        }
        for (i in out.indices) out[i] = (out[i] - low) / (high - low)
        return out
    }

    private fun ease(t: Float) = t * t * (3f - 2f * t)
}
