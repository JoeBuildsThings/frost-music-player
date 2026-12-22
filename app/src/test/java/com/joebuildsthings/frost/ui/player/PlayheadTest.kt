package com.joebuildsthings.frost.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayheadTest {

    @Test
    fun fractionStaysInRange() {
        assertEquals(0.5f, fractionOf(60_000L, 120_000L), 0.0001f)
        assertEquals(1f, fractionOf(130_000L, 120_000L), 0f)
        assertEquals(0f, fractionOf(-5L, 120_000L), 0f)
        assertEquals(0f, fractionOf(5_000L, 0L), 0f)
    }

    @Test
    fun positionIsTheWayBack() {
        assertEquals(72_500L, positionAt(0.5f, 145_000L))
        assertEquals(145_000L, positionAt(1.4f, 145_000L))
        assertEquals(0L, positionAt(0.5f, -1L))
        val tenHours = 36_000_000L
        assertEquals(tenHours, positionAt(1f, tenHours))
    }

    @Test
    fun timesAreSpokenInWords() {
        assertEquals("0 seconds", spokenTime(0L))
        assertEquals("1 second", spokenTime(1_900L))
        assertEquals("1 minute 5 seconds", spokenTime(65_000L))
        assertEquals("2 minutes", spokenTime(120_000L))
        assertEquals("1 hour 2 minutes 9 seconds", spokenTime(3_729_000L))
        assertEquals("0 seconds", spokenTime(-4L))
    }

    @Test
    fun speedsHaveNoTrailingZero() {
        assertEquals("1", speedLabel(1f))
        assertEquals("1.25", speedLabel(1.25f))
        assertEquals("0.75", speedLabel(0.75f))
    }

    @Test
    fun closesWhenPulledFarOrThrown() {
        val height = 1000f
        assertTrue(shouldClose(pulled = 200f, velocity = 0f, height = height, fast = 900f))
        assertTrue(shouldClose(pulled = 40f, velocity = 1200f, height = height, fast = 900f))
        assertFalse(shouldClose(pulled = 40f, velocity = 100f, height = height, fast = 900f))
        assertFalse("thrown back up", shouldClose(pulled = 400f, velocity = -1200f, height = height, fast = 900f))
        assertFalse("never pulled", shouldClose(pulled = 0f, velocity = 5000f, height = height, fast = 900f))
        assertFalse("not measured yet", shouldClose(pulled = 10f, velocity = 5000f, height = 0f, fast = 900f))
    }
}
