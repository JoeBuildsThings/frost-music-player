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

    private val themes = listOf(LightPalette, DarkPalette)

    private fun assertReads(name: String, p: FrostPalette, on: Color) {
        assertTrue("ink $name ${ratio(p.ink, on)}", ratio(p.ink, on) >= 4.5)
        assertTrue("muted $name ${ratio(p.inkMuted, on)}", ratio(p.inkMuted, on) >= 4.5)
        assertTrue("accent $name ${ratio(p.accent, on)}", ratio(p.accent, on) >= 4.5)
        assertTrue("heart $name ${ratio(heartFor(p), on)}", ratio(heartFor(p), on) >= 3.0)
    }

    /** Every point of the frost, for covers of every hue next to every other. */
    @Test
    fun textReadsEverywhereOnTheFrostOfAnyCover() {
        themes.forEach { p ->
            for (a in 0 until 360 step 30) for (b in 0 until 360 step 30) for (l in listOf(0.15f, 0.5f, 0.85f)) {
                val cells = listOf(Color.hsl(a.toFloat(), 1f, l), Color.hsl(b.toFloat(), 0.9f, l))
                frostColors(cells, p).distinct().forEach { assertReads("dark=${p.dark} $a $b $l", p, it) }
            }
        }
    }

    @Test
    fun aCoverWithoutColourLeavesTheFrostItsOwn() {
        themes.forEach { p ->
            val grey = List(25) { Color(0xFF777777) }
            assertEquals(null, leading(grey))
            assertEquals(frostColors(null, p), frostColors(grey, p))
            frostColors(null, p).forEach { assertReads("dark=${p.dark} plain", p, it) }
        }
    }

    /** The complaint this guards against: a page so pale it was only white. */
    @Test
    fun theFrostIsNeverJustWhite() {
        val plain = frostColors(null, LightPalette)
        val coloured = plain.count { maxOf(it.red, it.green, it.blue) - minOf(it.red, it.green, it.blue) > 0.12f }
        assertTrue("$coloured of ${plain.size}", coloured > plain.size * 0.6)
    }

    @Test
    fun theSecondColourIsAnotherHue() {
        val red = Color(0xFFD02020)
        val almostRed = Color(0xFFC03018)
        val blue = Color(0xFF3050A0)
        assertEquals(red to blue, leading(listOf(blue, almostRed, red)))
        assertEquals(red to red, leading(listOf(red, almostRed)))
    }

    @Test
    fun lettersReadOnTheTileOfAnyName() {
        themes.forEach { p ->
            for (i in 0 until 400) assertTrue(ratio(p.ink, tileColor("name $i", p)) >= 4.5)
            assertEquals(tileColor("Eternity", p), tileColor(" eternity ", p))
        }
    }

    @Test
    fun patchKeepsTheVividColourNotMud() {
        val side = COVER_CELLS * 2
        val green = 0xFF1E8A3C.toInt()
        val black = 0xFF101010.toInt()
        val cells = ArtPalette.cellsOf(IntArray(side * side) { if (it % 2 == 0) green else black }, side)
        assertEquals(COVER_CELLS * COVER_CELLS, cells.size)
        assertTrue(cells.all { it.green > it.red * 2 && it.green > it.blue * 1.5f })
    }
}
