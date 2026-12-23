package com.joebuildsthings.frost.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Shown instead of the library until Frost may read the songs. [blocked] once Android stops asking. */
@Composable
internal fun PermissionGate(blocked: Boolean, onAllow: () -> Unit, onSettings: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        if (blocked) {
            PageNote(
                "Frost cannot see your music",
                "Access was turned down, so there is nothing to play yet. Open settings, choose Permissions, and allow music and audio.",
                actionLabel = "Open settings",
                onAction = onSettings
            )
        } else {
            PageNote(
                "Let Frost find your music",
                "Frost plays the songs already on this phone, and needs your permission to read them. " +
                    "Android asks you next. Your files stay where they are.",
                actionLabel = "Allow access",
                onAction = onAllow
            )
        }
    }
}
