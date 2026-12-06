package com.joebuildsthings.frost.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.joebuildsthings.frost.BuildConfig
import com.joebuildsthings.frost.update.InstallState
import com.joebuildsthings.frost.update.Release
import com.joebuildsthings.frost.update.UpdateDecision
import com.joebuildsthings.frost.update.UpdateViewModel

@Composable
fun UpdateDialog(updates: UpdateViewModel) {
    val (release, required) = when (val d = updates.decision) {
        UpdateDecision.None -> return
        is UpdateDecision.Optional -> d.latest to false
        is UpdateDecision.Required -> d.latest to true
    }
    val behind = (updates.decision as? UpdateDecision.Required)?.behind ?: 0

    when (val state = updates.install) {
        InstallState.Idle -> OfferDialog(updates, release, required, behind)
        is InstallState.Downloading -> DownloadingDialog(updates, release, state.progress)
        is InstallState.NeedsPermission -> PermissionDialog(updates, release, required)
        is InstallState.Ready -> ReadyDialog(updates, release, required)
        is InstallState.Failed -> FailedDialog(updates, release, required, state.message)
    }
}

/** No dismiss buttons on a required update; otherwise the given ones. */
private fun optionalButton(required: Boolean, content: @Composable () -> Unit): (@Composable () -> Unit)? =
    if (required) null else content

/** Blocks back and outside taps when the update is required or a download is running. */
private fun props(locked: Boolean) =
    DialogProperties(dismissOnBackPress = !locked, dismissOnClickOutside = !locked)

@Composable
private fun OfferDialog(updates: UpdateViewModel, release: Release, required: Boolean, behind: Int) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { if (!required) updates.later() },
        properties = props(required),
        title = { Text(if (required) "Update required" else "Update available") },
        text = {
            ReleaseText(
                if (required) {
                    "You are $behind versions behind. Install Frost ${release.version} to keep using the app. " +
                        "Your library, playlists and favorites stay as they are."
                } else {
                    "Frost ${release.version} is out. You have ${BuildConfig.VERSION_NAME}."
                },
                release.notes
            )
        },
        confirmButton = {
            TextButton(onClick = { updates.update(context, release) }) {
                Text(if (required) "Update now" else "Update", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = optionalButton(required) {
            Row {
                TextButton(onClick = { updates.skip() }) { Text("Skip this version") }
                TextButton(onClick = { updates.later() }) { Text("Later") }
            }
        }
    )
}

@Composable
private fun DownloadingDialog(updates: UpdateViewModel, release: Release, progress: Float) {
    AlertDialog(
        onDismissRequest = { },
        properties = props(true),
        title = { Text("Downloading Frost ${release.version}") },
        text = {
            Column {
                if (progress < 0f) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text("Downloading")
                } else {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text("${(progress * 100).toInt()}%")
                }
            }
        },
        confirmButton = { },
        dismissButton = {
            TextButton(onClick = { updates.cancelDownload() }) { Text("Cancel") }
        }
    )
}

@Composable
private fun PermissionDialog(updates: UpdateViewModel, release: Release, required: Boolean) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { if (!required) updates.later() },
        properties = props(required),
        title = { Text("One more step") },
        text = {
            Text(
                "Frost ${release.version} is downloaded. Android needs your permission for Frost to install it. " +
                    "Turn on \"Allow from this source\", then come back and the update starts."
            )
        },
        confirmButton = {
            TextButton(onClick = { updates.allowInstalls(context) }) {
                Text("Open settings", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = optionalButton(required) {
            TextButton(onClick = { updates.later() }) { Text("Later") }
        }
    )
}

@Composable
private fun ReadyDialog(updates: UpdateViewModel, release: Release, required: Boolean) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { if (!required) updates.later() },
        properties = props(required),
        title = { Text("Ready to install") },
        text = { Text("Frost ${release.version} is downloaded. If the installer closed, open it again.") },
        confirmButton = {
            TextButton(onClick = { updates.openInstaller(context) }) {
                Text("Install", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = optionalButton(required) {
            TextButton(onClick = { updates.later() }) { Text("Later") }
        }
    )
}

@Composable
private fun FailedDialog(updates: UpdateViewModel, release: Release, required: Boolean, message: String) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { if (!required) updates.later() },
        properties = props(required),
        title = { Text("Update did not finish") },
        text = { Text("$message. Check your connection and try again, or download it in your browser.") },
        confirmButton = {
            TextButton(onClick = { updates.update(context, release) }) {
                Text("Try again", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = { updates.openInBrowser(context, release) }) { Text("Use browser") }
        }
    )
}

@Composable
private fun ReleaseText(summary: String, notes: String) {
    Column {
        Text(summary)
        if (notes.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(notes, maxLines = 8, overflow = TextOverflow.Ellipsis)
        }
    }
}
