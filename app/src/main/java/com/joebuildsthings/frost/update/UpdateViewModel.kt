package com.joebuildsthings.frost.update

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.joebuildsthings.frost.BuildConfig
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

private const val TAG = "FrostUpdate"
private const val PREFS = "frost_update"
private const val KEY_FEED = "feed"
private const val KEY_CHECKED_AT = "checked_at"
private const val KEY_SKIPPED = "skipped_tag"
private const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L

/** Where an in app update is. The dialog draws itself from this. */
sealed interface InstallState {
    data object Idle : InstallState
    /** [progress] runs from 0 to 1, or is negative when the size is unknown. */
    data class Downloading(val progress: Float) : InstallState
    /** Downloaded, waiting for the user to allow Frost to install apps. */
    data class NeedsPermission(val apk: File) : InstallState
    /** Handed to the installer. Kept so the user can open it again. */
    data class Ready(val apk: File) : InstallState
    data class Failed(val message: String) : InstallState
}

/**
 * Checks GitHub Releases at most every six hours. The last feed is cached, so a required
 * update stays required while offline. Dev builds from CI (versionName with "-dev") never nag.
 */
class UpdateViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val repo = BuildConfig.UPDATE_REPO
    private val installed = AppVersion.parse(BuildConfig.VERSION_NAME)
        ?.takeIf { it.preRelease?.startsWith("dev") != true }

    var decision by mutableStateOf<UpdateDecision>(UpdateDecision.None)
        private set

    var install by mutableStateOf<InstallState>(InstallState.Idle)
        private set

    private var downloadJob: Job? = null

    /** Declared before init, which starts the first check. */
    private var checking = false

    /** "Later" hides an optional prompt until the next launch without skipping the version. */
    private var dismissedThisSession = false

    init {
        prefs.getString(KEY_FEED, null)?.let { decision = decideFrom(it) }
        // Once Frost is up to date, a leftover downloaded APK is only wasted space.
        if (decision == UpdateDecision.None) {
            viewModelScope.launch(Dispatchers.IO) { UpdateInstaller.clear(getApplication()) }
        }
        refreshIfStale()
    }

    /**
     * Called whenever Frost comes back to the foreground. Picks up a release published while
     * the app was open, and finishes an install once the user has allowed it in Settings.
     */
    fun onResume(context: Context) {
        refreshIfStale()
        val state = install
        if (state is InstallState.NeedsPermission && UpdateInstaller.canInstall(context)) {
            launchInstaller(context, state.apk)
        }
    }

    private fun decideFrom(feed: String): UpdateDecision {
        val d = UpdatePolicy.decide(installed, ReleaseFeed.parse(feed, repo), prefs.getString(KEY_SKIPPED, null))
        return if (d is UpdateDecision.Optional && dismissedThisSession) UpdateDecision.None else d
    }

    private fun refreshIfStale() {
        if (installed == null || checking) return
        val last = prefs.getLong(KEY_CHECKED_AT, 0L)
        if (System.currentTimeMillis() - last < CHECK_INTERVAL_MS) return
        checking = true
        viewModelScope.launch {
            try {
                val feed = withContext(Dispatchers.IO) { ReleaseFeed.fetch(repo) }
                prefs.edit()
                    .putString(KEY_FEED, feed)
                    .putLong(KEY_CHECKED_AT, System.currentTimeMillis())
                    .apply()
                decision = decideFrom(feed)
            } catch (e: Exception) {
                // Offline or rate limited: keep the cached decision and try again next launch.
                Log.i(TAG, "Update check skipped: ${e.message}")
            } finally {
                checking = false
            }
        }
    }

    fun skip() {
        val d = decision as? UpdateDecision.Optional ?: return
        prefs.edit().putString(KEY_SKIPPED, d.latest.tag).apply()
        decision = UpdateDecision.None
    }

    fun later() {
        if (decision !is UpdateDecision.Optional) return
        dismissedThisSession = true
        decision = UpdateDecision.None
    }

    /**
     * Downloads the update inside Frost with progress, then opens Android's installer.
     * Android 6.0 cannot install from the app's own files, so it falls back to the browser.
     */
    fun update(context: Context, release: Release) {
        if (!UpdateInstaller.supported) {
            openInBrowser(context, release)
            return
        }
        if (downloadJob?.isActive == true) return
        val app = getApplication<Application>()
        install = InstallState.Downloading(0f)
        downloadJob = viewModelScope.launch {
            try {
                val apk = withContext(Dispatchers.IO) {
                    runInterruptible {
                        UpdateInstaller.download(app, release) { p ->
                            // Only while still downloading, so a late tick never hides the next step.
                            viewModelScope.launch { if (install is InstallState.Downloading) install = InstallState.Downloading(p) }
                        }
                    }
                }
                // The application context, so a screen rotated mid download is never held.
                if (UpdateInstaller.canInstall(app)) {
                    launchInstaller(app, apk)
                } else {
                    install = InstallState.NeedsPermission(apk)
                }
            } catch (e: CancellationException) {
                install = InstallState.Idle
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Update download failed", e)
                install = InstallState.Failed(e.message ?: "The download did not finish")
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        install = InstallState.Idle
    }

    fun allowInstalls(context: Context) {
        try {
            UpdateInstaller.openInstallPermission(context)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No settings screen for install permission", e)
            install = InstallState.Failed("Allow Frost to install apps in Settings, then try again")
        }
    }

    fun openInstaller(context: Context) {
        val apk = (install as? InstallState.Ready)?.apk ?: return
        launchInstaller(context, apk)
    }

    private fun launchInstaller(context: Context, apk: File) {
        try {
            UpdateInstaller.install(context, apk)
            install = InstallState.Ready(apk)
        } catch (e: Exception) {
            Log.w(TAG, "Could not open the installer", e)
            install = InstallState.Failed("Could not open the installer")
        }
    }

    /** Opens the APK download in the browser; Android's installer takes it from there. */
    fun openInBrowser(context: Context, release: Release) {
        fun open(url: String) = context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        try {
            open(release.apkUrl)
        } catch (e: ActivityNotFoundException) {
            try {
                open(release.pageUrl)
            } catch (e2: ActivityNotFoundException) {
                Log.w(TAG, "No app can open the download link", e2)
            }
        }
    }
}
