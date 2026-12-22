package com.joebuildsthings.frost.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EqBandsTest {

    @Test
    fun labelsCarryARealSign() {
        assertEquals("+6", dbLabel(600))
        assertEquals("\u22123", dbLabel(-300))
        assertEquals("0", dbLabel(0))
        assertEquals("0", dbLabel(-20))
        assertEquals("+7", dbLabel(720))
    }

    @Test
    fun levelsAreSpokenInWords() {
        assertEquals("plus 6 decibels", dbSpoken(600))
        assertEquals("minus 1 decibel", dbSpoken(-100))
        assertEquals("0 decibels", dbSpoken(0))
    }

    @Test
    fun frequenciesReadNaturally() {
        assertEquals("60 Hz", freqLabel(60, short = false))
        assertEquals("60", freqLabel(60, short = true))
        assertEquals("3.6 kHz", freqLabel(3600, short = false))
        assertEquals("14k", freqLabel(14000, short = true))
        assertEquals("60 hertz", freqSpoken(60))
        assertEquals("3.6 kilohertz", freqSpoken(3600))
    }

    @Test
    fun everyPresetIsRecognisedAtUsualBandCounts() {
        for (bands in 5..10) for (max in listOf(1000, 1200, 1500)) {
            EqPresets.forEach { (kind, _) ->
                assertEquals(kind, matchingPreset(presetLevels(kind, bands, max), max))
            }
        }
    }

    @Test
    fun presetsMatchWhatThePlayerSets() {
        assertEquals(listOf(900, 900, 300, 0, 0), presetLevels(1, 5, 1500))
        assertEquals(listOf(-300, 0, 900, 900, 0), presetLevels(2, 5, 1500))
        assertEquals(listOf(0, 0, 300, 900, 900), presetLevels(3, 5, 1500))
    }

    @Test
    fun aSettingOfOnesOwnMatchesNoPreset() {
        assertNull(matchingPreset(listOf(600, 300, 0, -200, 400), 1500))
        assertNull(matchingPreset(emptyList(), 1500))
    }

    @Test
    fun draggingAwayAndBackCountsAsThePresetAgain() {
        // 1200 gives a preset level of 720, and a slider comes back to 700.
        val levels = presetLevels(1, 5, 1200).map { toDb(it) * 100 }
        assertEquals(1, matchingPreset(levels, 1200))
    }
}
