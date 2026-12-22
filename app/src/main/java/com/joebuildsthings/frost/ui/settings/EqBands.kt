package com.joebuildsthings.frost.ui.settings

import kotlin.math.abs
import kotlin.math.roundToInt

// Android reports levels in millibels: 100 of them make one decibel.

internal fun toDb(millibels: Int): Int = (millibels / 100f).roundToInt()

/** "+6", "0", or a real minus sign in front of a cut. */
internal fun dbLabel(millibels: Int): String {
    val db = toDb(millibels)
    return when {
        db > 0 -> "+$db"
        db < 0 -> "\u2212${-db}"
        else -> "0"
    }
}

internal fun dbSpoken(millibels: Int): String {
    val db = toDb(millibels)
    val sign = if (db > 0) "plus " else if (db < 0) "minus " else ""
    return sign + abs(db) + if (abs(db) == 1) " decibel" else " decibels"
}

/** 3600 is "3.6", 14000 is "14". */
private fun kilo(hz: Int): String {
    val tenths = (hz / 100f).roundToInt()
    return if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
}

/** [short] leaves out the unit where columns are narrow: "60" and "3.6k". */
internal fun freqLabel(hz: Int, short: Boolean): String = when {
    hz < 1000 -> if (short) "$hz" else "$hz Hz"
    else -> kilo(hz) + if (short) "k" else " kHz"
}

internal fun freqSpoken(hz: Int): String = if (hz < 1000) "$hz hertz" else "${kilo(hz)} kilohertz"

internal val EqPresets = listOf(0 to "Flat", 1 to "Bass", 2 to "Vocal", 3 to "Treble")

/** The levels FrostViewModel.applyEqPreset sets. Kept in step with it by EqBandsTest. */
internal fun presetLevels(kind: Int, bands: Int, max: Int): List<Int> {
    val amp = max * 6 / 10
    return List(bands) { i ->
        when (kind) {
            1 -> if (i < 2) amp else if (i == 2) amp / 3 else 0
            2 -> if (i == 0) -amp / 3 else if (i in 2..3) amp else 0
            3 -> if (i >= bands - 2) amp else if (i == bands - 3) amp / 3 else 0
            else -> 0
        }
    }
}

/**
 * The preset the sliders stand at now, or null for a setting of one's own. Compared in whole
 * decibels, the steps a slider moves in, so dragging away and back counts as the preset again.
 */
internal fun matchingPreset(levels: List<Int>, max: Int): Int? {
    if (levels.isEmpty()) return null
    val now = levels.map(::toDb)
    return EqPresets.firstOrNull { (kind, _) -> presetLevels(kind, levels.size, max).map(::toDb) == now }?.first
}
