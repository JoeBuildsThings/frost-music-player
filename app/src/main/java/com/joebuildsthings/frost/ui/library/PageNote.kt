package com.joebuildsthings.frost.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.ui.EmptyNote
import com.joebuildsthings.frost.ui.FrostIcons

/** An [EmptyNote] for a whole page, centered between the bars. Scrolls, so a short screen loses nothing. */
@Composable
internal fun PageNote(
    title: String,
    body: String,
    topPad: Dp = 0.dp,
    bottomPad: Dp = 0.dp,
    actionLabel: String? = null,
    icon: ImageVector = FrostIcons.MusicNote,
    onAction: () -> Unit = {}
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(top = topPad, bottom = bottomPad)
    ) {
        val room = maxHeight
        Box(Modifier.verticalScroll(rememberScrollState())) {
            Box(Modifier.heightIn(min = room), contentAlignment = Alignment.Center) {
                EmptyNote(title, body, actionLabel, icon = icon, onAction = onAction)
            }
        }
    }
}
