package com.joebuildsthings.frost.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.joebuildsthings.frost.BuildConfig
import com.joebuildsthings.frost.FrostViewModel
import com.joebuildsthings.frost.playback.GainMode
import com.joebuildsthings.frost.ui.settings.Choice
import com.joebuildsthings.frost.ui.settings.ChoiceSheet
import com.joebuildsthings.frost.ui.settings.EqPresets
import com.joebuildsthings.frost.ui.settings.PageFrame
import com.joebuildsthings.frost.ui.settings.PageTitle
import com.joebuildsthings.frost.ui.settings.ReadingWidth
import com.joebuildsthings.frost.ui.settings.SettingRow
import com.joebuildsthings.frost.ui.settings.SwitchRow
import com.joebuildsthings.frost.ui.settings.matchingPreset
import com.joebuildsthings.frost.ui.theme.FrostType
import com.joebuildsthings.frost.ui.theme.InkMuted

private const val GITHUB_URL = "https://github.com/JoeBuildsThings"

private val BackupTypes = arrayOf("application/json", "text/plain", "application/octet-stream")
private val PlaylistTypes = arrayOf(
    "audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl", "application/x-mpegurl",
    "text/plain", "application/octet-stream"
)

private val GainChoices = listOf(
    Choice(GainMode.OFF, "Off", "Songs play as they were made"),
    Choice(GainMode.TRACK, "Track", "Every song sounds about as loud as the next"),
    Choice(GainMode.ALBUM, "Album", "Loud and quiet songs on one album keep their difference")
)
private val FadeChoices = listOf(
    Choice(0, "Off"), Choice(2000, "2 seconds"), Choice(4000, "4 seconds"), Choice(8000, "8 seconds")
)
private val ShortChoices = listOf(
    Choice(0, "Show all songs"), Choice(30, "Shorter than 30 seconds"), Choice(60, "Shorter than 1 minute")
)

private enum class Sheet { GAIN, FADE, SHORT, SLEEP }

private fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

/** Few phones lack an app for these, but the ones that do must not crash. */
private fun Context.tryOpen(vararg intents: Intent) {
    for (intent in intents) {
        try {
            startActivity(intent)
            return
        } catch (e: ActivityNotFoundException) {
            continue
        } catch (e: SecurityException) {
            continue
        }
    }
    toast("No app on this phone can open that")
}

private fun <I> Context.tryLaunch(launcher: ManagedActivityResultLauncher<I, *>, input: I) = try {
    launcher.launch(input)
} catch (e: ActivityNotFoundException) {
    toast("This phone has no file picker")
}

private fun web(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))

private fun equalizerNow(vm: FrostViewModel): String {
    if (!vm.eqOn) return if (vm.bass >= 10) "Off, with bass boost" else "Off"
    val preset = matchingPreset(vm.eqLevels, vm.eqMax) ?: return "On"
    return "On, " + EqPresets.first { it.first == preset }.second
}

@Composable
fun SettingsScreen(vm: FrostViewModel, bottomPad: Dp, onBack: () -> Unit, onOpen: (Overlay) -> Unit) {
    val context = LocalContext.current
    val list = rememberLazyListState()
    val scrolled by remember { derivedStateOf { list.canScrollBackward } }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    var foldersOpen by rememberSaveable { mutableStateOf(false) }

    val backupSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri) { ok -> context.toast(if (ok) "Backup saved" else "Could not save the backup") }
    }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importBackup(uri) { result ->
                context.toast(
                    when {
                        result == null -> "That file is not a Frost backup"
                        result.second == 0 -> "Backup restored"
                        else -> "Backup restored. ${countOf(result.second, "song is", "songs are")} not on this phone"
                    }
                )
            }
        }
    }
    val playlistPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.importPlaylist(uri) { found ->
                context.toast(
                    when (found) {
                        null -> "Could not read that playlist"
                        0 -> "None of those songs are on this phone"
                        else -> "Playlist imported with ${countOf(found, "song")}"
                    }
                )
            }
        }
    }

    PageFrame(scrolled = scrolled, width = ReadingWidth, onBack = onBack, bar = { PageTitle("Settings") }) { topPad ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val side = ((maxWidth - ReadingWidth) / 2).coerceAtLeast(0.dp)
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = side, end = side, top = topPad, bottom = bottomPad)
            ) {
                item(key = "appearance") { SectionTitle("Appearance") }
                item(key = "themes") { ThemePicker(vm.theme) { vm.updateTheme(it) } }

                if (canBlur) {
                    item(key = "glass") {
                        SwitchRow(
                            "Live glass",
                            "Blurs the music moving behind the bars. Turn it off if scrolling feels slow.",
                            vm.liveGlass
                        ) { vm.updateLiveGlass(it) }
                    }
                }

                item(key = "sound") { SectionTitle("Sound") }
                if (vm.eqFreqs.isNotEmpty() && vm.eqMax > vm.eqMin) {
                    item(key = "eq") {
                        SettingRow("Equalizer", equalizerNow(vm), Icons.AutoMirrored.Rounded.KeyboardArrowRight) {
                            onOpen(Overlay.Equalizer)
                        }
                    }
                }
                item(key = "gain") {
                    SettingRow("Volume leveling", GainChoices.now(vm.gainMode)) { sheet = Sheet.GAIN }
                }
                item(key = "fade") {
                    SettingRow("Fade between songs", FadeChoices.now(vm.fadeMs)) { sheet = Sheet.FADE }
                }
                item(key = "silence") {
                    SwitchRow("Skip silence", "Cuts long quiet parts inside songs", vm.skipSilence) { vm.updateSkipSilence(it) }
                }
                item(key = "games") {
                    SwitchRow(
                        "Keep playing during games",
                        "Other apps cannot pause it, but calls do",
                        vm.keepPlaying
                    ) { vm.updateKeepPlaying(it) }
                }
                item(key = "sleep") {
                    SettingRow("Sleep timer", SleepChoices.firstOrNull { it.first == vm.sleepMinutes }?.second ?: "On") {
                        sheet = Sheet.SLEEP
                    }
                }
                item(key = "battery") {
                    SettingRow("Battery settings", "For when music stops with the screen off") {
                        context.tryOpen(
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        )
                    }
                }

                item(key = "library") { SectionTitle("Library") }
                item(key = "short") {
                    SettingRow("Hide short songs", ShortChoices.now(vm.minSeconds)) { sheet = Sheet.SHORT }
                }
                if (vm.allFolders.isNotEmpty()) {
                    val hidden = vm.allFolders.count { it.path in vm.excluded }
                    item(key = "folders") {
                        SettingRow(
                            "Hidden folders",
                            if (hidden == 0) "None" else countOf(hidden, "folder"),
                            if (foldersOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            modifier = Modifier.semantics { stateDescription = if (foldersOpen) "Expanded" else "Collapsed" }
                        ) { foldersOpen = !foldersOpen }
                    }
                    if (foldersOpen) {
                        item(key = "folders_about") {
                            Text(
                                "Switch a folder off to keep its songs out of your library. No files are deleted.",
                                color = InkMuted,
                                style = FrostType.detail,
                                modifier = Modifier.padding(start = 36.dp, end = 20.dp, top = 4.dp, bottom = 4.dp)
                            )
                        }
                        val twins = vm.allFolders.groupBy { it.name }.filterValues { it.size > 1 }.keys
                        items(vm.allFolders, key = { "f_" + it.path }) { folder ->
                            val shown = folder.path !in vm.excluded
                            val songs = countOf(folder.tracks.size, "song")
                            SwitchRow(
                                label = folder.name,
                                detail = if (folder.name in twins) "$songs in ${folder.path}" else songs,
                                checked = shown,
                                onState = "Shown in library",
                                offState = "Hidden",
                                startPad = 36.dp
                            ) { vm.setFolderHidden(folder.path, !it) }
                        }
                    }
                }
                item(key = "scan") {
                    SettingRow(
                        "Scan again",
                        if (vm.refreshing) "Looking for music" else "${countOf(vm.tracks.size, "song")} in your library",
                        enabled = !vm.refreshing
                    ) { vm.scan() }
                }

                item(key = "lyrics") { SectionTitle("Lyrics") }
                item(key = "online") {
                    SwitchRow(
                        "Online lyrics",
                        "For songs without lyrics of their own. The title, artist, album and length are sent to lrclib.net.",
                        vm.onlineLyrics
                    ) { vm.updateOnlineLyrics(it) }
                }
                item(key = "clear") {
                    SettingRow("Clear saved lyrics", "Removes lyrics Frost has kept on this phone") {
                        vm.clearLyricsCache()
                        context.toast("Saved lyrics cleared")
                    }
                }

                item(key = "backup") { SectionTitle("Backup") }
                item(key = "save") {
                    SettingRow("Back up", "Saves playlists, favorites, play counts and settings") {
                        context.tryLaunch(backupSaver, "Frost backup.json")
                    }
                }
                item(key = "restore") {
                    SettingRow("Restore", "Adds a backup and brings back its settings") {
                        context.tryLaunch(backupPicker, BackupTypes)
                    }
                }
                item(key = "import") {
                    SettingRow("Import playlist", "Opens an M3U file from another player") {
                        context.tryLaunch(playlistPicker, PlaylistTypes)
                    }
                }

                item(key = "about") { SectionTitle("About") }
                if (BuildConfig.SUPPORT_URL.isNotBlank()) {
                    item(key = "support") {
                        SettingRow("Buy me a coffee", "Support Frost") { context.tryOpen(web(BuildConfig.SUPPORT_URL)) }
                    }
                }
                item(key = "github") {
                    SettingRow("GitHub", "github.com/JoeBuildsThings", FrostIcons.GitHub) { context.tryOpen(web(GITHUB_URL)) }
                }
                item(key = "version") { SettingRow("Version", BuildConfig.VERSION_NAME) }
            }
        }
    }

    when (sheet) {
        Sheet.GAIN -> ChoiceSheet(
            "Volume leveling", "Uses loudness tags saved in your files. Songs without them play as they are.",
            GainChoices, vm.gainMode, { sheet = null }
        ) { vm.updateGainMode(it) }
        Sheet.FADE -> ChoiceSheet(
            "Fade between songs", "The end of a song fades out and the next one fades in.",
            FadeChoices, vm.fadeMs, { sheet = null }
        ) { vm.updateFade(it) }
        Sheet.SHORT -> ChoiceSheet(
            "Hide short songs", "Keeps voice notes and ringtones out of your library.",
            ShortChoices, vm.minSeconds, { sheet = null }
        ) { vm.updateMinSeconds(it) }
        Sheet.SLEEP -> SleepSheet(vm) { sheet = null }
        null -> Unit
    }
}

private fun <T> List<Choice<T>>.now(value: T): String = firstOrNull { it.value == value }?.label.orEmpty()
