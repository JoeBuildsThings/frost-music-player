package com.joebuildsthings.frost.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.joebuildsthings.frost.appearance.ThemeId
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassTest {

    private fun ratio(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    /** The glass as Haze paints it: held to the limit per channel, then tinted. */
    private fun glassOver(behind: Color, p: FrostPalette): Color {
        val limit = glassLimit(p)
        fun hold(c: Float, l: Float) = if (p.dark) minOf(c, l) else maxOf(c, l)
        val held = Color(hold(behind.red, limit.red), hold(behind.green, limit.green), hold(behind.blue, limit.blue))
        return lerp(held, glassBase(p), GLASS_TINT)
    }

    @Test
    fun barLabelsReadOverAnyCover() {
        ThemeId.entries.map(::paletteFor).forEach { p ->
            for (r in 0..4) for (g in 0..4) for (b in 0..4) {
                val glass = glassOver(Color(r / 4f, g / 4f, b / 4f), p)
                listOf("ink" to p.ink, "muted" to p.inkMuted, "accent" to p.accent).forEach { (name, c) ->
                    assertTrue("$name on ${p.material} dark=${p.dark} over $r$g$b: ${ratio(c, glass)}", ratio(c, glass) >= 4.5f)
                }
            }
        }
    }
}
