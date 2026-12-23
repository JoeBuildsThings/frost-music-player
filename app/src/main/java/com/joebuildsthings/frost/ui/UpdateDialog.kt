package com.joebuildsthings.frost.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.BuildConfig
import com.joebuildsthings.frost.ui.settings.NoteKind
import com.joebuildsthings.frost.ui.settings.NoteLine
import com.joebuildsthings.frost.ui.settings.plainNotes
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.Ink
import com.joebuildsthings.frost.ui.theme.InkMuted
import com.joebuildsthings.frost.update.UpdateDecision
import com.joebuildsthings.frost.update.UpdateViewModel

@Composable
fun UpdateDialog(updates: UpdateViewModel) {
    val context = LocalContext.current
    when (val d = updates.decision) {
        UpdateDecision.None -> Unit

        is UpdateDecision.Optional -> UpdateCard(
            title = "Update available",
            summary = "Frost ${d.latest.version} is ready. You have ${BuildConfig.VERSION_NAME}.",
            notes = d.latest.notes,
            onUpdate = { updates.download(context, d.latest) },
            onLater = { updates.later() },
            onSkip = { updates.skip() }
        )

        is UpdateDecision.Required -> UpdateCard(
            title = "Update needed",
            summary = "You are ${d.behind} versions behind. Install Frost ${d.latest.version} to keep using the app. " +
                "Your songs, playlists and favorites stay as they are.",
            notes = d.latest.notes,
            onUpdate = { updates.download(context, d.latest) }
        )
    }
}

/** Without [onLater] there is no way past it: back and a tap outside do nothing. */
@Composable
internal fun UpdateCard(
    title: String,
    summary: String,
    notes: String,
    onUpdate: () -> Unit,
    onLater: (() -> Unit)? = null,
    onSkip: (() -> Unit)? = null
) {
    val lines = remember(notes) { plainNotes(notes) }
    GlassDialog(onDismiss = { onLater?.invoke() }) {
        DialogTitle(title)
        // Only this part gives way when the notes are long, so the buttons are always in reach.
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp)
        ) {
            Text(summary, color = InkMuted, style = FrostType.body)
            if (lines.isNotEmpty()) {
                Text(
                    "What's new",
                    color = Ink,
                    style = FrostType.section,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() }
                )
                lines.forEach { NoteText(it) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (onLater != null) GhostButton("Later", onLater, Modifier.weight(1f))
            PrimaryButton("Update", onUpdate, Modifier.weight(1f))
        }
        if (onSkip != null) QuietButton("Skip this version", onSkip)
    }
}

@Composable
private fun NoteText(line: NoteLine) {
    when (line.kind) {
        NoteKind.HEADING -> Text(line.text, color = Ink, style = FrostType.row, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
        NoteKind.TEXT -> Text(line.text, color = Ink, style = FrostType.body, modifier = Modifier.padding(bottom = 6.dp))
        NoteKind.BULLET -> Row(Modifier.padding(bottom = 4.dp)) {
            Text("\u2022", color = InkMuted, style = FrostType.body, modifier = Modifier.width(16.dp).clearAndSetSemantics { })
            Text(line.text, color = Ink, style = FrostType.body)
        }
    }
}

/** A choice few people want, kept out of the way of the two buttons above it. */
@Composable
private fun QuietButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = InkMuted, style = FrostType.button)
    }
}
