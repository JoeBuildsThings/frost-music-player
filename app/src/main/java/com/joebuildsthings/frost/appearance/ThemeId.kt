package com.joebuildsthings.frost.appearance

/**
 * The themes a listener can pick in Settings. Keys are what gets stored, so never rename one.
 * Frost and Night are the original frost looks; the rest set frosted glass on a real material.
 */
enum class ThemeId(val key: String, val label: String, val dark: Boolean) {
    FROST("frost", "Frost", false),
    NIGHT("night", "Night", true),
    WALNUT("walnut", "Walnut", true),
    MAPLE("maple", "Maple", false),
    LAWN("lawn", "Lawn", false),
    PITCH("pitch", "Pitch", true);

    companion object {
        fun fromKey(key: String?): ThemeId? = entries.firstOrNull { it.key == key }
    }
}
