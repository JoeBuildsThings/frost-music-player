package com.joebuildsthings.frost.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WashTest {

    private fun ratio(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun textReadsOnTheWashOfAnyCover() {
        listOf(LightPalette, DarkPalette).forEach { p ->
            for (hue in 0 until 360 step 5) for (s in listOf(0f, 0.3f, 0.7f, 1f)) for (l in listOf(0.1f, 0.5f, 0.9f)) {
                val wash = washOf(Color.hsl(hue.toFloat(), s, l), p)
                val name = "dark=${p.dark} hue=$hue s=$s l=$l"
                assertTrue("ink $name ${ratio(p.ink, wash)}", ratio(p.ink, wash) >= 4.5)
                assertTrue("muted $name ${ratio(p.inkMuted, wash)}", ratio(p.inkMuted, wash) >= 4.5)
                assertTrue("accent $name ${ratio(p.accent, wash)}", ratio(p.accent, wash) >= 4.5)
                assertTrue("heart $name ${ratio(heartFor(p), wash)}", ratio(heartFor(p), wash) >= 3.0)
            }
        }
    }

    @Test
    fun coverColourIsTheCommonVividHueNotMud() {
        val green = 0xFF1E8A3C.toInt()
        val skin = 0xFF8A5030.toInt()
        val black = 0xFF101010.toInt()
        val pixels = IntArray(100) { if (it < 50) green else if (it < 70) skin else black }
        val c = Color(ArtPalette.dominant(pixels))
        assertTrue(c.green > c.red * 2)
        assertEquals(0xFF101010.toInt(), ArtPalette.dominant(IntArray(50) { black }))
    }
}
