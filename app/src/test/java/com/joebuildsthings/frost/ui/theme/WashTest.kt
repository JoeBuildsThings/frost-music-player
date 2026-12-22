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

    /** Between two patches the frost blends their colours, so the blends have to read too. */
    @Test
    fun textReadsBetweenTwoPatches() {
        listOf(LightPalette, DarkPalette).forEach { p ->
            for (a in 0 until 360 step 15) for (b in 0 until 360 step 15) {
                val one = washOf(Color.hsl(a.toFloat(), 1f, 0.5f), p)
                val two = washOf(Color.hsl(b.toFloat(), 1f, 0.5f), p)
                val mixed = Color((one.red + two.red) / 2, (one.green + two.green) / 2, (one.blue + two.blue) / 2)
                assertTrue("dark=${p.dark} $a $b", listOf(p.ink, p.inkMuted, p.accent).all { ratio(it, mixed) >= 4.5 })
            }
        }
    }

    @Test
    fun patchKeepsTheVividColourNotMud() {
        val side = FROST_CELLS * 2
        val green = 0xFF1E8A3C.toInt()
        val black = 0xFF101010.toInt()
        val cells = ArtPalette.cellsOf(IntArray(side * side) { if (it % 2 == 0) green else black }, side)
        assertEquals(FROST_CELLS * FROST_CELLS, cells.size)
        assertTrue(cells.all { it.green > it.red * 2 && it.green > it.blue * 1.5f })
    }
}
