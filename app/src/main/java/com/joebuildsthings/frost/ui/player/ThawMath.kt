package com.joebuildsthings.frost.ui.player

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/** How a piece of glass is tinted so the icon on it stays readable: which ink, and how much veil. */
data class GlassLook(val darkInk: Boolean, val veil: Float)

/** The veil a piece of glass needs under dark ink and under light ink. */
data class GlassNeeds(val darkInk: Float, val lightInk: Float)

/** The numbers behind the Now Playing screen, kept free of Android types so they can be tested. */
object ThawMath {

    const val MIN_VEIL = 0.10f
    const val MAX_VEIL = 0.92f

    /** Veil over the blurred cover beside the thawed part. Dark ice needs less to look like ice. */
    const val FROST_VEIL = 0.80f
    const val DARK_FROST_VEIL = 0.62f

    /** The grey of the crystals along the edge, which can sit right behind an icon. */
    const val ICE_GREY = 0.98f

    /** Veil wherever text sits on the frost. Keeps secondary text at 4.5:1 over any cover. */
    const val TEXT_VEIL = 0.93f

    /** Android 12 and older: veil that carries either ink over any cover, as nothing else can. */
    const val FLAT_VEIL = 0.72f

    /** The sRGB grey of the dark icons, #0B2230, by luminance. */
    const val INK_GREY = 0.125f

    private const val TARGET_CONTRAST = 4.5f

    /**
     * Covers are square and phones are not. The cover fills the width and may grow by a fifth
     * to use the space above the controls; past that its sides would be lost, so the ice
     * reflects it instead.
     */
    fun coverSide(width: Float, clearHeight: Float): Float =
        if (width <= 0f) 0f else (clearHeight * 0.68f).coerceIn(width, width * 1.2f)

    /** Folds a coordinate back and forth inside 0..size, like a mirrored texture. */
    fun mirror(v: Float, size: Float): Float {
        if (size <= 0f) return 0f
        val period = size * 2f
        val m = v - floor(v / period) * period
        return if (m > size) period - m else m
    }

    fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun luminance(grey: Float): Float =
        if (grey <= 0.04045f) grey / 12.92f else ((grey + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()

    fun contrast(greyA: Float, greyB: Float): Float {
        val a = luminance(greyA)
        val b = luminance(greyB)
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }

    /** sRGB grey with the same luminance as a colour. */
    fun greyOf(r: Float, g: Float, b: Float): Float {
        val l = 0.2126f * luminance(r) + 0.7152f * luminance(g) + 0.0722f * luminance(b)
        return if (l <= 0.0031308f) l * 12.92f else (1.055 * l.toDouble().pow(1 / 2.4) - 0.055).toFloat()
    }

    /**
     * What each ink would need to read on one piece of glass. [darkest] and [lightest] are the
     * extremes of what lies under it, so an icon across the ice edge is judged on its worst side.
     */
    fun needs(darkest: Float, lightest: Float): GlassNeeds = GlassNeeds(
        darkInk = veilNeeded { contrast(mix(darkest, 1f, it), INK_GREY) },
        lightInk = veilNeeded { contrast(1f, mix(lightest, INK_GREY, it)) }
    )

    /** Controls that sit together share one ink: the one whose worst case needs the least veil. */
    fun darkInkFor(group: List<GlassNeeds>): Boolean =
        group.isEmpty() || group.maxOf { it.darkInk } <= group.maxOf { it.lightInk }

    private inline fun veilNeeded(contrastAt: (Float) -> Float): Float {
        var veil = MIN_VEIL
        while (veil < MAX_VEIL && contrastAt(veil) < TARGET_CONTRAST) veil += 0.02f
        return veil.coerceAtMost(MAX_VEIL)
    }

    /** Small steps are playback moving on; anything bigger is a seek or a new song. */
    fun isJump(from: Float, to: Float): Boolean = abs(from - to) > 0.02f
}
