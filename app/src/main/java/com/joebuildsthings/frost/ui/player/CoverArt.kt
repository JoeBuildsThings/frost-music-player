package com.joebuildsthings.frost.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import com.joebuildsthings.frost.data.ArtCache
import com.joebuildsthings.frost.ui.theme.FrostPalette

private const val COVER_PX = 1080
private const val SOFT_PX = 96

/** A cover ready to be frozen: sharp, heavily blurred, and as a small grid of greys. */
class CoverArt(val sharp: Bitmap, val soft: Bitmap, private val greys: FloatArray) {

    /** Average grey at a point on the cover, both 0..1. */
    fun greyAt(u: Float, v: Float): Float {
        val x = (u * (SOFT_PX - 1)).toInt().coerceIn(0, SOFT_PX - 1)
        val y = (v * (SOFT_PX - 1)).toInt().coerceIn(0, SOFT_PX - 1)
        return greys[y * SOFT_PX + x]
    }

    companion object {
        /** Slow; call off the main thread. */
        fun load(context: Context, albumId: Long, palette: FrostPalette): CoverArt {
            // The first cover also pays for the noise tile, so the first frame does not.
            FrostNoise.bitmap
            return from(ArtCache.load(context, albumId, COVER_PX) ?: blank(palette))
        }

        fun from(original: Bitmap): CoverArt {
            // Pixels of a hardware bitmap cannot be read, and some phones hand one out.
            val source = if (Build.VERSION.SDK_INT >= 26 && original.config == Bitmap.Config.HARDWARE) {
                original.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                original
            }
            val side = minOf(source.width, source.height)
            val square = if (source.width == source.height) {
                source
            } else {
                Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
            }
            // Halving first averages every pixel; one big jump to 96 would shimmer.
            var small = square
            while (small.width >= SOFT_PX * 4) {
                small = Bitmap.createScaledBitmap(small, small.width / 2, small.height / 2, true)
            }
            small = Bitmap.createScaledBitmap(small, SOFT_PX, SOFT_PX, true)
            val px = IntArray(SOFT_PX * SOFT_PX)
            small.getPixels(px, 0, SOFT_PX, 0, 0, SOFT_PX, SOFT_PX)
            val greys = FloatArray(px.size) {
                val c = px[it]
                ThawMath.greyOf(
                    (c shr 16 and 0xFF) / 255f,
                    (c shr 8 and 0xFF) / 255f,
                    (c and 0xFF) / 255f
                )
            }
            repeat(3) { boxBlur(px, SOFT_PX, 5) }
            val soft = Bitmap.createBitmap(SOFT_PX, SOFT_PX, Bitmap.Config.ARGB_8888)
            soft.setPixels(px, 0, SOFT_PX, 0, 0, SOFT_PX, SOFT_PX)
            return CoverArt(square, soft, greys)
        }

        /** Songs without a cover still need something for the ice to melt off. */
        private fun blank(p: FrostPalette): Bitmap {
            val size = 480
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawColor(p.accent.toArgb())
            val plain = p.blobBlue == p.bgTop
            val tones = if (plain) {
                listOf(p.bgTop, p.inkMuted, p.bgBottom)
            } else {
                listOf(p.blobSky, p.blobPeach, p.blobMint)
            }
            tones.forEachIndexed { i, tone ->
                paint.color = tone.toArgb()
                canvas.drawCircle(size * (0.24f + 0.30f * i), size * (0.72f - 0.20f * i), size * (0.30f - 0.06f * i), paint)
            }
            return bitmap
        }

        private fun boxBlur(px: IntArray, side: Int, radius: Int) {
            val out = IntArray(px.size)
            blurRows(px, out, side, radius)
            blurRows(out, px, side, radius)
        }

        /** Blurs along rows and writes the result transposed, so two passes blur both ways. */
        private fun blurRows(src: IntArray, dst: IntArray, side: Int, radius: Int) {
            val count = radius * 2 + 1
            for (y in 0 until side) {
                for (x in 0 until side) {
                    var r = 0
                    var g = 0
                    var b = 0
                    for (k in -radius..radius) {
                        val c = src[y * side + (x + k).coerceIn(0, side - 1)]
                        r += c shr 16 and 0xFF
                        g += c shr 8 and 0xFF
                        b += c and 0xFF
                    }
                    dst[x * side + y] = (0xFF shl 24) or (r / count shl 16) or (g / count shl 8) or (b / count)
                }
            }
        }
    }
}
