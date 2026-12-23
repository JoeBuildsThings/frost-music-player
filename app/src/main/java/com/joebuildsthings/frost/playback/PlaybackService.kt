package com.joebuildsthings.frost.playback

import android.content.Intent
import android.content.SharedPreferences
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.metadata.id3.InternalFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.joebuildsthings.frost.data.LibraryBuilder
import com.joebuildsthings.frost.data.LibraryCache
import com.joebuildsthings.frost.data.SessionStore
import com.joebuildsthings.frost.data.UserStore
import com.joebuildsthings.frost.data.applyEdits
import com.joebuildsthings.frost.data.queueWindow
import com.joebuildsthings.frost.widget.FrostWidgets
import java.util.concurrent.Executors

private const val TAG = "FrostService"
private const val SESSION_SAVE_INTERVAL_MS = 10_000L
private const val MAX_SAVED_QUEUE_SIZE = 2000
private const val MAX_ERROR_STREAK = 10
internal const val MAX_SLEEP_MINUTES = 480
private const val FADE_TICK_MS = 50L

internal fun sanitizeSleepMinutes(minutes: Int): Int = when {
    minutes == FrostSession.SLEEP_END_OF_TRACK -> minutes
    minutes <= 0 -> 0
    else -> minutes.coerceAtMost(MAX_SLEEP_MINUTES)
}

/** The library tree is rebuilt at most this often while a car screen browses it. */
private const val TREE_MAX_AGE_MS = 30_000L

/**
 * Apps allowed to browse the whole library besides Frost itself and trusted system controllers.
 * Any installed app can connect to an exported media service, and the song list is private.
 */
private val BROWSE_ALLOWLIST = setOf(
    "com.google.android.projection.gearhead",
    "com.google.android.carassistant",
    "com.google.android.googlequicksearchbox",
    "com.google.android.wearable.app",
    "com.android.systemui"
)

@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    private var session: MediaLibrarySession? = null
    private var exo: ExoPlayer? = null
    private var queue: QueuePlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private lateinit var prefs: SharedPreferences
    private lateinit var sessionStore: SessionStore
    private lateinit var callGuard: CallGuard
    private val io = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var destroying = false

    private var keepPlaying = PlaybackPrefs.KEEP_PLAYING_DEFAULT
    private var pausedForCall = false
    private var errorStreak = 0

    // Volume shaping. The player volume is levelling gain times the fade, both 0 to 1.
    private var gainMode = GainMode.OFF
    private var levelVolume = 1f
    private var fadeMs = 0L
    private var fadeVolume = 1f
    private var fadeInArmed = false

    @Volatile
    private var tree: TreeData? = null
    @Volatile
    private var treeBuiltAt = 0L

    // Sleep timer. Lives here, not in the UI, so it survives the app being closed.
    private var sleepEndAtWall = 0L
    private var sleepEndAtElapsed = 0L
    private var sleepMinutes = 0

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private val periodicSave = object : Runnable {
        override fun run() {
            val player = exo ?: return
            saveSession(player)
            if (!destroying && player.isPlaying) handler.postDelayed(this, SESSION_SAVE_INTERVAL_MS)
        }
    }

    private val fadeTick = object : Runnable {
        override fun run() {
            val player = exo ?: return
            updateFade(player)
            if (!destroying && fadeMs > 0L && player.isPlaying) handler.postDelayed(this, FADE_TICK_MS)
        }
    }

    private val sleepFire = Runnable {
        exo?.pause()
        clearSleep()
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
        when (key) {
            PlaybackPrefs.KEEP_PLAYING -> {
                keepPlaying = p.getBoolean(PlaybackPrefs.KEEP_PLAYING, PlaybackPrefs.KEEP_PLAYING_DEFAULT)
                exo?.setAudioAttributes(audioAttributes, !keepPlaying)
                exo?.let { updateCallGuard(it) }
            }
            PlaybackPrefs.EQ_ON, PlaybackPrefs.EQ_LEVELS, PlaybackPrefs.BASS -> applyEffects()
            PlaybackPrefs.SKIP_SILENCE -> exo?.skipSilenceEnabled = p.getBoolean(PlaybackPrefs.SKIP_SILENCE, false)
            PlaybackPrefs.REPLAY_GAIN -> {
                gainMode = p.getInt(PlaybackPrefs.REPLAY_GAIN, GainMode.OFF)
                exo?.let { levelVolume = levelFor(it.currentTracks) }
                applyVolume()
            }
            PlaybackPrefs.FADE_MS -> {
                fadeMs = p.getInt(PlaybackPrefs.FADE_MS, 0).toLong().coerceAtLeast(0L)
                fadeVolume = 1f
                fadeInArmed = false
                applyVolume()
                exo?.let { restartFadeTick(it) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PlaybackPrefs.FILE, MODE_PRIVATE)
        sessionStore = SessionStore(this)
        keepPlaying = prefs.getBoolean(PlaybackPrefs.KEEP_PLAYING, PlaybackPrefs.KEEP_PLAYING_DEFAULT)
        gainMode = prefs.getInt(PlaybackPrefs.REPLAY_GAIN, GainMode.OFF)
        fadeMs = prefs.getInt(PlaybackPrefs.FADE_MS, 0).toLong().coerceAtLeast(0L)
        callGuard = CallGuard(this, ::onCallStarted, ::onCallEnded)

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, !keepPlaying)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.skipSilenceEnabled = prefs.getBoolean(PlaybackPrefs.SKIP_SILENCE, false)
        exo = player
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        player.addListener(PlayerEvents(player))
        attachEffects(player.audioSessionId)
        val queuePlayer = QueuePlayer(player)
        queue = queuePlayer
        session = MediaLibrarySession.Builder(this, queuePlayer, LibraryCallback()).build()
        publishSleep()
    }

    private inner class PlayerEvents(private val player: ExoPlayer) : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) = attachEffects(audioSessionId)

        override fun onPlayerError(error: PlaybackException) = skipBrokenItem(player, error)

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) errorStreak = 0
            rescheduleSleep()
            restartFadeTick(player)
        }

        override fun onTracksChanged(tracks: Tracks) {
            levelVolume = levelFor(tracks)
            applyVolume()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // Only songs that follow on by themselves fade in. A skip starts at full volume.
            fadeInArmed = fadeMs > 0L && (
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                )
            updateFade(player)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                fadeInArmed = false
                updateFade(player)
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                sleepMinutes == FrostSession.SLEEP_END_OF_TRACK
            ) {
                clearSleep()
            }
            // A manual play during a call means the user wants music, so stop managing it.
            if (playWhenReady) pausedForCall = false
        }

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_POSITION_DISCONTINUITY,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_PLAY_WHEN_READY_CHANGED,
                    Player.EVENT_PLAYBACK_STATE_CHANGED
                )
            ) {
                saveSession(player)
            }
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_PLAY_WHEN_READY_CHANGED,
                    Player.EVENT_MEDIA_METADATA_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED
                )
            ) {
                publishWidget(player)
            }
            updatePeriodicSave(player)
            updateCallGuard(player)
        }
    }

    // ---------- volume levelling and fades ----------

    /**
     * Reads ReplayGain tags from the playing audio track. ExoPlayer reports tracks when the new
     * song starts playing, so on gapless transitions the level can settle a moment late.
     */
    private fun levelFor(tracks: Tracks): Float {
        if (gainMode == GainMode.OFF) return 1f
        val tags = HashMap<String, String>()
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_AUDIO || !group.isSelected) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSelected(i)) continue
                val metadata = group.getTrackFormat(i).metadata ?: continue
                for (j in 0 until metadata.length()) {
                    when (val entry = metadata.get(j)) {
                        is TextInformationFrame -> {
                            val name = entry.description
                            if (entry.id == "TXXX" && name != null) tags[name] = entry.values.firstOrNull().orEmpty()
                        }
                        is VorbisComment -> tags[entry.key] = entry.value
                        is InternalFrame -> tags[entry.description] = entry.text
                    }
                }
            }
        }
        return ReplayGain.volumeFor(ReplayGain.pick(tags, gainMode))
    }

    private fun updateFade(player: Player) {
        if (fadeMs <= 0L) {
            fadeVolume = 1f
        } else {
            val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
            val fadeOut = player.hasNextMediaItem() &&
                player.repeatMode != Player.REPEAT_MODE_ONE &&
                !(exo?.pauseAtEndOfMediaItems ?: false)
            fadeVolume = fadeFactor(player.currentPosition, duration, fadeMs, fadeInArmed, fadeOut)
            if (fadeInArmed && player.currentPosition >= fadeMs) fadeInArmed = false
        }
        applyVolume()
    }

    private fun restartFadeTick(player: Player) {
        handler.removeCallbacks(fadeTick)
        if (fadeMs > 0L && player.isPlaying && !destroying) handler.post(fadeTick)
    }

    private fun applyVolume() {
        exo?.volume = (levelVolume * fadeVolume).coerceIn(0f, 1f)
    }

    // ---------- errors ----------

    /**
     * A deleted, moved or corrupt file leaves ExoPlayer idle with an error, and nothing would
     * recover it. Drop the broken item and carry on with the rest of the queue. The streak cap
     * stops a runaway loop when, say, the SD card holding the whole queue is unmounted.
     */
    private fun skipBrokenItem(player: ExoPlayer, error: PlaybackException) {
        Log.w(TAG, "Skipping unplayable item: ${error.errorCodeName}", error)
        if (player.mediaItemCount == 0) return
        errorStreak++
        val resume = player.playWhenReady
        player.removeMediaItem(player.currentMediaItemIndex)
        if (player.mediaItemCount == 0) return
        if (errorStreak >= MAX_ERROR_STREAK) {
            player.pause()
            return
        }
        player.prepare()
        if (resume) player.play()
    }

    // ---------- calls when audio focus is off ----------

    private fun updateCallGuard(player: Player) {
        if (keepPlaying && (player.playWhenReady || pausedForCall)) callGuard.start() else callGuard.stop()
        if (!keepPlaying) pausedForCall = false
    }

    private fun onCallStarted() {
        val player = exo ?: return
        if (player.playWhenReady) {
            player.pause()
            pausedForCall = true
        }
    }

    private fun onCallEnded() {
        val player = exo ?: return
        if (pausedForCall) {
            pausedForCall = false
            player.play()
        }
    }

    // ---------- sleep timer ----------

    private fun setSleep(minutes: Int) {
        handler.removeCallbacks(sleepFire)
        exo?.pauseAtEndOfMediaItems = false
        sleepEndAtWall = 0L
        sleepEndAtElapsed = 0L
        sleepMinutes = 0
        val cleanMinutes = sanitizeSleepMinutes(minutes)
        when {
            cleanMinutes == FrostSession.SLEEP_END_OF_TRACK -> {
                sleepMinutes = cleanMinutes
                exo?.pauseAtEndOfMediaItems = true
            }
            cleanMinutes > 0 -> {
                val ms = cleanMinutes * 60_000L
                sleepMinutes = cleanMinutes
                sleepEndAtWall = System.currentTimeMillis() + ms
                sleepEndAtElapsed = SystemClock.elapsedRealtime() + ms
                rescheduleSleep()
            }
        }
        publishSleep()
    }

    /**
     * Handler time stops while the CPU sleeps, so the deadline is kept in elapsedRealtime and
     * the callback is re-aimed whenever playback state changes. Playback holds a wake lock, so
     * while music is playing the callback fires on time.
     */
    private fun rescheduleSleep() {
        handler.removeCallbacks(sleepFire)
        if (sleepEndAtElapsed == 0L) return
        val left = sleepEndAtElapsed - SystemClock.elapsedRealtime()
        if (left <= 0L) sleepFire.run() else handler.postDelayed(sleepFire, left)
    }

    private fun clearSleep() = setSleep(0)

    private fun publishSleep() {
        session?.setSessionExtras(
            Bundle().apply {
                putLong(FrostSession.EXTRA_SLEEP_END_AT, sleepEndAtWall)
                putInt(FrostSession.EXTRA_SLEEP_MINUTES, sleepMinutes)
            }
        )
    }

    // ---------- persistence ----------

    private fun updatePeriodicSave(player: Player) {
        handler.removeCallbacks(periodicSave)
        if (!destroying && player.isPlaying) handler.postDelayed(periodicSave, SESSION_SAVE_INTERVAL_MS)
    }

    private fun saveSession(player: Player) {
        if (destroying || player.mediaItemCount == 0) return
        val currentIndex = player.currentMediaItemIndex
        val window = queueWindow(currentIndex, player.mediaItemCount, MAX_SAVED_QUEUE_SIZE)
        val entries = ArrayList<Pair<Int, Long>>(window.count())
        for (index in window) {
            player.getMediaItemAt(index).mediaId.toLongOrNull()?.let { entries.add(index to it) }
        }
        if (entries.isEmpty()) return
        val savedIndex = entries.indexOfFirst { it.first == currentIndex }.coerceAtLeast(0)
        val ids = entries.map { it.second }
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        io.execute { sessionStore.save(ids, savedIndex, positionMs) }
    }

    private fun publishWidget(player: Player) {
        val meta = player.mediaMetadata
        prefs.edit()
            .putString(PlaybackPrefs.W_TITLE, meta.title?.toString())
            .putString(PlaybackPrefs.W_ARTIST, meta.artist?.toString())
            .putString(PlaybackPrefs.W_ALBUM, meta.albumTitle?.toString())
            .putLong(PlaybackPrefs.W_ALBUM_ID, player.currentMediaItem?.albumIdOrZero() ?: 0L)
            .putBoolean(PlaybackPrefs.W_PLAYING, player.playWhenReady)
            .putBoolean(PlaybackPrefs.W_SHUFFLE, player.shuffleModeEnabled)
            .putInt(PlaybackPrefs.W_REPEAT, player.repeatMode)
            .apply()
        FrostWidgets.pushAll(this)
    }

    // ---------- audio effects ----------

    private fun attachEffects(sessionId: Int) {
        releaseEffects()
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        try {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val freqs = (0 until bands).joinToString(";") { (eq.getCenterFreq(it.toShort()) / 1000).toString() }
            prefs.edit().putString(PlaybackPrefs.EQ_INFO, "${range[0]},${range[1]},$freqs").apply()
        } catch (e: Exception) {
            Log.w(TAG, "Equalizer unavailable", e)
        }
        try {
            bassBoost = BassBoost(0, sessionId)
        } catch (e: Exception) {
            Log.w(TAG, "Bass boost unavailable", e)
        }
        applyEffects()
    }

    private fun applyEffects() {
        val on = prefs.getBoolean(PlaybackPrefs.EQ_ON, false)
        val levels = prefs.getString(PlaybackPrefs.EQ_LEVELS, "")
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?: emptyList()
        val bass = prefs.getInt(PlaybackPrefs.BASS, 0)
        try {
            equalizer?.let { eq ->
                val range = eq.bandLevelRange
                for (i in 0 until eq.numberOfBands.toInt()) {
                    val level = (levels.getOrNull(i) ?: 0).coerceIn(range[0].toInt(), range[1].toInt())
                    eq.setBandLevel(i.toShort(), level.toShort())
                }
                eq.setEnabled(on)
            }
            bassBoost?.let { bb ->
                if (bb.strengthSupported) bb.setStrength(bass.coerceIn(0, 1000).toShort())
                bb.setEnabled(bass > 0)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Effects failed", e)
        }
    }

    private fun releaseEffects() {
        try {
            equalizer?.release()
            bassBoost?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Effects release failed", e)
        }
        equalizer = null
        bassBoost = null
    }

    // ---------- library tree for Android Auto and other browsers ----------

    /** Blocking. Builds the same filtered, edited library the app shows. */
    private fun loadTree(): TreeData {
        val now = SystemClock.elapsedRealtime()
        tree?.let { if (now - treeBuiltAt < TREE_MAX_AGE_MS) return it }
        val user = UserStore(this).load()
        val raw = applyEdits(LibraryCache(this).load().orEmpty(), user.edits)
        val library = LibraryBuilder.build(raw, user.excluded, user.minSeconds, user.sortMode)
        val data = TreeData(library, user.favorites, user.recent, user.playlists)
        tree = data
        treeBuiltAt = now
        return data
    }

    private fun <T> onIo(block: () -> T): ListenableFuture<T> {
        val future = SettableFuture.create<T>()
        io.execute {
            try {
                future.set(block())
            } catch (e: Exception) {
                future.setException(e)
            }
        }
        return future
    }

    private fun isOwnApp(controller: MediaSession.ControllerInfo): Boolean =
        controller.isPackageNameVerified && controller.packageName == packageName

    private fun canBrowse(controller: MediaSession.ControllerInfo): Boolean =
        isOwnApp(controller) ||
            controller.isTrusted ||
            controller.packageName in BROWSE_ALLOWLIST

    private fun BrowseNode.toMediaItem(): MediaItem {
        val song = track
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setSubtitle(subtitle.ifEmpty { null })
            .setIsBrowsable(song == null)
            .setIsPlayable(song != null)
        if (song != null) {
            meta.setArtist(song.artist).setAlbumTitle(song.album).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        } else {
            meta.setMediaType(
                when {
                    id == LibraryTree.ALBUMS -> MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS
                    id == LibraryTree.ARTISTS -> MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS
                    id == LibraryTree.PLAYLISTS -> MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS
                    id.startsWith("album/") -> MediaMetadata.MEDIA_TYPE_ALBUM
                    id.startsWith("artist/") -> MediaMetadata.MEDIA_TYPE_ARTIST
                    id == LibraryTree.SONGS -> MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                    else -> MediaMetadata.MEDIA_TYPE_PLAYLIST
                }
            )
        }
        if (albumId > 0L) meta.setArtworkUri(albumArtUri(albumId))
        return MediaItem.Builder().setMediaId(id).setMediaMetadata(meta.build()).build()
    }

    private fun songId(item: MediaItem): Long? = LibraryTree.trackIdOf(item.mediaId)?.takeIf { it > 0L }

    /** Turns an id a controller sends into a playable item. Nothing else the controller claims about it is used. */
    private fun resolve(item: MediaItem, data: TreeData?): MediaItem? {
        val id = songId(item) ?: return null
        val known = data?.byId?.get(id)
        return known?.toMediaItem(withUri = true) ?: bareMediaItem(id)
    }

    // ---------- lifecycle ----------

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        session?.player?.let { saveSession(it) }
        // Default: keeps the service when playing, otherwise pauses and stops it.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        session?.player?.let { saveSession(it) }
        destroying = true
        handler.removeCallbacks(periodicSave)
        handler.removeCallbacks(sleepFire)
        handler.removeCallbacks(fadeTick)
        callGuard.stop()
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        releaseEffects()
        session?.let {
            it.player.release()
            it.release()
        }
        session = null
        exo = null
        queue = null
        io.shutdown()
        super.onDestroy()
    }

    // ---------- session callback ----------

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            // Any app can connect to an exported service. One that is not trusted may pause and skip,
            // but not read the library or change the queue.
            if (!canBrowse(controller)) {
                val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                    .remove(Player.COMMAND_SET_MEDIA_ITEM)
                    .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(SessionCommands.EMPTY)
                    .setAvailablePlayerCommands(playerCommands)
                    .build()
            }
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            if (isOwnApp(controller)) {
                commands.add(FrostSession.SET_SLEEP).add(FrostSession.MOVE).add(FrostSession.CLEAR_UP_NEXT)
            }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands.build())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (!isOwnApp(controller)) {
                return Futures.immediateFuture(
                    SessionResult(SessionError(SessionError.ERROR_PERMISSION_DENIED, "Not allowed"))
                )
            }
            when (customCommand.customAction) {
                FrostSession.ACTION_SET_SLEEP -> setSleep(args.getInt(FrostSession.ARG_MINUTES, 0))
                FrostSession.ACTION_MOVE ->
                    queue?.moveInPlayOrder(args.getInt(FrostSession.ARG_FROM, -1), args.getInt(FrostSession.ARG_TO, -1))
                FrostSession.ACTION_CLEAR_UP_NEXT -> queue?.clearUpNext()
                else -> return Futures.immediateFuture(
                    SessionResult(SessionError(SessionError.ERROR_NOT_SUPPORTED, "Unknown command"))
                )
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            if (!canBrowse(browser)) {
                return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            // Drop the cached tree so a new browsing session sees fresh playlists and favorites.
            treeBuiltAt = 0L
            return Futures.immediateFuture(LibraryResult.ofItem(LibraryTree.root().toMediaItem(), params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            if (!canBrowse(browser)) {
                return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            return onIo {
                val nodes = LibraryTree.children(parentId, loadTree())
                if (nodes == null) {
                    LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                } else {
                    val size = pageSize.coerceAtLeast(1).toLong()
                    val from = (page.coerceAtLeast(0) * size).coerceAtMost(nodes.size.toLong()).toInt()
                    val to = (from + size).coerceAtMost(nodes.size.toLong()).toInt()
                    LibraryResult.ofItemList(nodes.subList(from, to).map { it.toMediaItem() }, params)
                }
            }
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            if (!canBrowse(browser)) {
                return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            return onIo {
                val node = LibraryTree.find(mediaId, loadTree())
                if (node == null) LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                else LibraryResult.ofItem(node.toMediaItem(), null)
            }
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            if (!canBrowse(browser)) {
                return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            io.execute {
                val count = LibraryTree.search(query, loadTree()).size
                handler.post { this@PlaybackService.session?.notifySearchResultChanged(browser, query, count, params) }
            }
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            if (!canBrowse(browser)) {
                return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED))
            }
            return onIo {
                val nodes = LibraryTree.search(query, loadTree())
                val size = pageSize.coerceAtLeast(1).toLong()
                val from = (page.coerceAtLeast(0) * size).coerceAtMost(nodes.size.toLong()).toInt()
                val to = (from + size).coerceAtMost(nodes.size.toLong()).toInt()
                LibraryResult.ofItemList(nodes.subList(from, to).map { it.toMediaItem() }, params)
            }
        }

        /**
         * Only MediaStore ids are accepted and the URI is always rebuilt from the id. The
         * service is exported, so any installed app can connect, and passing through a caller
         * supplied URI would let it make Frost open arbitrary content or file URIs with Frost's
         * storage permission. Browse ids such as "album/12|345" resolve to song 345.
         */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            if (!canBrowse(controller)) return Futures.immediateFuture(mutableListOf())
            // Frost's own items are kept as sent: they carry corrected titles and the play next mark.
            if (isOwnApp(controller) && mediaItems.none { LibraryTree.containerOf(it.mediaId) != null }) {
                return Futures.immediateFuture(
                    mediaItems.mapNotNull { item -> songId(item)?.let { item.buildUpon().setMediaId(it.toString()).setUri(audioUriFor(it)).build() } }
                        .toMutableList()
                )
            }
            return onIo {
                val data = loadTree()
                mediaItems.mapNotNull { resolve(it, data) }.toMutableList()
            }
        }

        /**
         * Tapping one song inside an album, artist or playlist on a car screen queues that whole
         * list and starts at the tapped song, the way it works inside the app.
         */
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaItemsWithStartPosition> {
            if (!canBrowse(controller)) {
                return Futures.immediateFailedFuture(SecurityException("Caller is not allowed to set media items"))
            }
            val single = mediaItems.singleOrNull()
            // A voice request arrives as an item with only a search query.
            val query = single?.requestMetadata?.searchQuery
            if (single != null && single.mediaId.isEmpty() && query != null) {
                return onIo {
                    val data = loadTree()
                    val found = LibraryTree.search(query, data, limit = 200).mapNotNull { it.track }
                    val songs = found.ifEmpty { data.library.tracks.shuffled() }
                    MediaItemsWithStartPosition(songs.map { it.toMediaItem(withUri = true) }, 0, 0L)
                }
            }
            val container = single?.let { LibraryTree.containerOf(it.mediaId) }
            val trackId = single?.let { LibraryTree.trackIdOf(it.mediaId) }
            if (single == null || container == null || trackId == null) {
                return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
            }
            return onIo {
                val data = loadTree()
                val songs = LibraryTree.tracksOf(container, data).orEmpty()
                val index = songs.indexOfFirst { it.id == trackId }
                if (index < 0) {
                    val item = resolve(single, data)
                    MediaItemsWithStartPosition(listOfNotNull(item), 0, startPositionMs.coerceAtLeast(0L))
                } else {
                    val position = if (startPositionMs == C.TIME_UNSET) 0L else startPositionMs
                    MediaItemsWithStartPosition(songs.map { it.toMediaItem(withUri = true) }, index, position)
                }
            }
        }

        /**
         * Rebuilds the last queue when play is pressed with nothing loaded: a Bluetooth or wired
         * headset button, the lockscreen or Quick Settings resume card, a car screen, or the
         * home screen widget after the app process was killed. After a reboot the system only asks
         * what the resume card should show, then the one song is enough.
         */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean
        ): ListenableFuture<MediaItemsWithStartPosition> {
            val result = SettableFuture.create<MediaItemsWithStartPosition>()
            io.execute {
                try {
                    val saved = sessionStore.load()
                    if (saved == null || saved.ids.isEmpty()) {
                        result.setException(UnsupportedOperationException("No saved queue to resume"))
                        return@execute
                    }
                    val edits = UserStore(this@PlaybackService).load().edits
                    val byId = applyEdits(LibraryCache(this@PlaybackService).load().orEmpty(), edits)
                        .associateBy { it.id }
                    val index = saved.index.coerceIn(0, saved.ids.lastIndex)
                    val ids = if (isForPlayback) saved.ids else listOf(saved.ids[index])
                    val items = ids.map { id -> byId[id]?.toMediaItem(withUri = true) ?: bareMediaItem(id) }
                    result.set(MediaItemsWithStartPosition(items, if (isForPlayback) index else 0, saved.positionMs))
                } catch (e: Exception) {
                    result.setException(e)
                }
            }
            return result
        }
    }
}
