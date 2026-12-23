package com.joebuildsthings.frost

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.joebuildsthings.frost.appearance.ThemeId
import com.joebuildsthings.frost.data.AlbumItem
import com.joebuildsthings.frost.data.ArtistItem
import com.joebuildsthings.frost.data.BackupCodec
import com.joebuildsthings.frost.data.FolderItem
import com.joebuildsthings.frost.data.GenreItem
import com.joebuildsthings.frost.data.LibraryBuilder
import com.joebuildsthings.frost.data.LibraryCache
import com.joebuildsthings.frost.data.LibrarySnapshot
import com.joebuildsthings.frost.data.M3u
import com.joebuildsthings.frost.data.MediaStoreRepository
import com.joebuildsthings.frost.data.Playlist
import com.joebuildsthings.frost.data.SessionStore
import com.joebuildsthings.frost.data.Track
import com.joebuildsthings.frost.data.TrackEdit
import com.joebuildsthings.frost.data.UserData
import com.joebuildsthings.frost.data.UserStore
import com.joebuildsthings.frost.data.applyEdits
import com.joebuildsthings.frost.data.nameKey
import com.joebuildsthings.frost.lyrics.Lyrics
import com.joebuildsthings.frost.lyrics.LyricsRepository
import com.joebuildsthings.frost.lyrics.LyricsResult
import com.joebuildsthings.frost.playback.FrostSession
import com.joebuildsthings.frost.playback.GainMode
import com.joebuildsthings.frost.playback.PlayOrder
import com.joebuildsthings.frost.playback.PlaybackPrefs
import com.joebuildsthings.frost.playback.PlaybackService
import com.joebuildsthings.frost.playback.asPlayNext
import com.joebuildsthings.frost.playback.navigationRepeat
import com.joebuildsthings.frost.playback.toMediaItem
import com.joebuildsthings.frost.playback.upNext
import com.joebuildsthings.frost.ui.BrowseBy
import com.joebuildsthings.frost.ui.strongPhone
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val TAG = "Frost"
private const val MAX_IMPORT_BYTES = 4 * 1024 * 1024

/** What the lyrics view shows for the current song. */
sealed interface LyricsState {
    data object Idle : LyricsState
    data object Loading : LyricsState
    data class Ready(val lyrics: Lyrics) : LyricsState
    data object Missing : LyricsState
    data object Offline : LyricsState
    data object Disabled : LyricsState
}

/** A play counts once this much of a song has been heard, scrobbler style: 30 s or half, whichever is shorter. */
internal fun playCountThresholdMs(durationMs: Long): Long =
    if (durationMs <= 0L) 30_000L else minOf(30_000L, durationMs / 2)

class FrostViewModel(app: Application) : AndroidViewModel(app) {

    private val store = UserStore(app)
    private val libraryCache = LibraryCache(app)
    private val sessionStore = SessionStore(app)
    private val lyricsRepo = LyricsRepository(app)
    /**
     * Plain executor rather than a coroutine dispatcher on purpose: work queued here still runs
     * after onCleared, so the last favorite or playlist edit before leaving the app is saved.
     */
    private val io = Executors.newSingleThreadExecutor()
    private val userReady = CompletableDeferred<Unit>()
    private val cacheChecked = CompletableDeferred<Unit>()
    private val pending = ArrayList<(MediaController) -> Unit>()
    private var controller: MediaController? = null
    private var rawTracks: List<Track> = emptyList()
    private var rawById: Map<Long, Track> = emptyMap()
    private var lyricsFor = -1L
    private var lyricsJob: Job? = null
    private var byId: Map<Long, Track> = emptyMap()
    private var restored = false
    private var countJob: Job? = null
    private var countedCurrent = false

    /** Set once the cached library turns out to be from an older Frost, until a scan replaces it. */
    private var cacheOutdated = false

    /** The shuffled order an edit should lead to, and the timeline it stands in for. */
    private var expectedOrder: Pair<Timeline, PlayOrder>? = null

    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set
    var albums by mutableStateOf<List<AlbumItem>>(emptyList())
        private set
    var artists by mutableStateOf<List<ArtistItem>>(emptyList())
        private set
    var genres by mutableStateOf<List<GenreItem>>(emptyList())
        private set
    var folders by mutableStateOf<List<FolderItem>>(emptyList())
        private set
    var allFolders by mutableStateOf<List<FolderItem>>(emptyList())
        private set
    var scanned by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set

    var favorites by mutableStateOf<Set<Long>>(emptySet())
        private set
    var playlists by mutableStateOf<List<Playlist>>(emptyList())
        private set
    var excluded by mutableStateOf<Set<String>>(emptySet())
        private set
    var minSeconds by mutableStateOf(30)
        private set
    var sortMode by mutableStateOf(0)
        private set
    var recent by mutableStateOf<List<Long>>(emptyList())
        private set
    var plays by mutableStateOf<Map<Long, Int>>(emptyMap())
        private set
    var edits by mutableStateOf<Map<Long, TrackEdit>>(emptyMap())
        private set
    var lyrics by mutableStateOf<LyricsState>(LyricsState.Idle)
        private set

    var current by mutableStateOf<Track?>(null)
        private set
    /** True until it is known whether the last queue comes back, so nobody is greeted as new by mistake. */
    var restoring by mutableStateOf(true)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var playWhenReady by mutableStateOf(false)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
        private set
    var speed by mutableStateOf(1f)
        private set
    var queue by mutableStateOf<List<Track>>(emptyList())
        private set
    var queueIndex by mutableStateOf(0)
        private set

    /** Queue indices of the songs after the current one, in the order they will really play. */
    var playOrder by mutableStateOf<List<Int>>(emptyList())
        private set

    /** Queue index that next and previous lead to with shuffle and repeat applied, -1 for none. */
    var nextIndex by mutableStateOf(C.INDEX_UNSET)
        private set
    var previousIndex by mutableStateOf(C.INDEX_UNSET)
        private set
    var sleepEndsAt by mutableStateOf(0L)
        private set
    var sleepMinutes by mutableStateOf(0)
        private set
    var keepPlaying by mutableStateOf(PlaybackPrefs.KEEP_PLAYING_DEFAULT)
        private set
    var theme by mutableStateOf(ThemeId.FROST)
        private set
    var songFilter by mutableStateOf(0)
        private set
    var browseBy by mutableStateOf(BrowseBy.ARTISTS)
        private set
    var onlineLyrics by mutableStateOf(true)
        private set
    var liveGlass by mutableStateOf(false)
        private set
    var skipSilence by mutableStateOf(false)
        private set
    var gainMode by mutableStateOf(GainMode.OFF)
        private set
    var fadeMs by mutableStateOf(0)
        private set

    var eqOn by mutableStateOf(false)
        private set
    var eqLevels by mutableStateOf<List<Int>>(emptyList())
        private set
    var eqFreqs by mutableStateOf<List<Int>>(emptyList())
        private set
    var eqMin by mutableStateOf(-1500)
        private set
    var eqMax by mutableStateOf(1500)
        private set
    var bass by mutableStateOf(0)
        private set

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) rebuildQueue(player)
            syncPlayer(player)
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                // Also fires on Repeat One loops, so replays count again.
                countJob?.cancel()
                countedCurrent = false
            }
            if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED)) {
                watchForPlayCount(player)
            }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) = readSleep(extras)
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == PlaybackPrefs.EQ_INFO) loadEq()
    }

    init {
        loadPlaybackPrefs()
        loadEq()
        prefs().registerOnSharedPreferenceChangeListener(prefsListener)
        viewModelScope.launch {
            // Read the library cache alongside user data instead of after it, so the
            // cached list is on screen sooner on slow phones.
            val cachedLoad = async(Dispatchers.IO) { libraryCache.read() }
            val data = withContext(Dispatchers.IO) { store.load() }
            favorites = data.favorites
            playlists = data.playlists
            excluded = data.excluded
            minSeconds = data.minSeconds
            recent = data.recent
            plays = data.plays
            sortMode = data.sortMode
            edits = data.edits
            userReady.complete(Unit)

            val cache = cachedLoad.await()
            val cached = cache?.tracks.orEmpty()
            cacheOutdated = cache?.current == false
            if (cached.isNotEmpty() && !scanned) {
                setRaw(cached)
                val visible = applyEdits(cached, edits)
                byId = visible.associateBy { it.id }
                val ex = excluded
                val min = minSeconds
                val sort = sortMode
                applyLibrary(withContext(Dispatchers.Default) { LibraryBuilder.build(visible, ex, min, sort) })
                scanned = true
                controller?.let {
                    rebuildQueue(it)
                    syncPlayer(it)
                }
                maybeRestore()
            }
            cacheChecked.complete(Unit)
        }
        connect()
    }

    private fun prefs(): SharedPreferences =
        getApplication<Application>().getSharedPreferences(PlaybackPrefs.FILE, Context.MODE_PRIVATE)

    private fun connect() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token)
            .setListener(controllerListener)
            .buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(playerListener)
                rebuildQueue(c)
                syncPlayer(c)
                readSleep(c.sessionExtras)
                pending.forEach { it(c) }
                pending.clear()
                maybeRestore()
            } catch (e: Exception) {
                Log.e(TAG, "Player connection failed", e)
                restoring = false
            }
        }, ContextCompat.getMainExecutor(app))
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else pending.add(block)
    }

    private fun rebuildQueue(player: Player) {
        val list = ArrayList<Track>(player.mediaItemCount)
        for (i in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(i)
            val id = item.mediaId.toLongOrNull()
            val known = if (id != null) byId[id] else null
            list.add(
                known ?: Track(
                    id = id ?: -1L,
                    title = item.mediaMetadata.title?.toString() ?: "Unknown",
                    artist = item.mediaMetadata.artist?.toString() ?: "",
                    album = "",
                    albumId = 0L,
                    trackNo = 0,
                    durationMs = 0L,
                    folder = ""
                )
            )
        }
        queue = list
    }

    private fun syncPlayer(player: Player) {
        isPlaying = player.isPlaying
        playWhenReady = player.playWhenReady
        shuffle = player.shuffleModeEnabled
        repeatMode = player.repeatMode
        speed = player.playbackParameters.speed
        queueIndex = player.currentMediaItemIndex
        current = queue.getOrNull(player.currentMediaItemIndex)
        if (current != null) restoring = false
        syncOrder(player)
    }

    private fun syncOrder(player: Player) {
        val timeline = player.currentTimeline
        val index = player.currentMediaItemIndex
        val shuffled = player.shuffleModeEnabled
        val repeat = navigationRepeat(player.repeatMode)
        val expected = expectedOrder?.takeIf { shuffled && it.first === timeline }?.second
        if (expected == null) expectedOrder = null
        if (index !in 0 until timeline.windowCount) {
            playOrder = emptyList()
            nextIndex = C.INDEX_UNSET
            previousIndex = C.INDEX_UNSET
            return
        }
        val wraps = repeat == Player.REPEAT_MODE_ALL
        fun after(i: Int): Int = expected?.next(i, wraps) ?: timeline.getNextWindowIndex(i, repeat, shuffled)
        nextIndex = after(index)
        previousIndex = expected?.previous(index, wraps) ?: timeline.getPreviousWindowIndex(index, repeat, shuffled)
        playOrder = upNext(index, MAX_PLAY_ORDER, ::after)
    }

    /**
     * Runs a queue edit. A controller forgets the shuffled order until the service answers, which
     * would flash a wrong list, so with shuffle on [reorder] works out the result ahead of it.
     */
    private fun editQueue(c: MediaController, reorder: (PlayOrder) -> PlayOrder, edit: () -> Unit) {
        val before = c.currentTimeline
        val order = if (c.shuffleModeEnabled) {
            expectedOrder?.takeIf { it.first === before }?.second ?: PlayOrder.of(before)
        } else {
            null
        }
        edit()
        val after = order?.let(reorder) ?: return
        if (after.getLength() != c.currentTimeline.windowCount) return
        expectedOrder = c.currentTimeline to after
        // The controller reports its change a moment later. The queue and its order must agree now.
        if (c.currentTimeline !== before) rebuildQueue(c)
        syncPlayer(c)
    }

    // ---------- history and session ----------

    /** Counts a play once the threshold has actually been heard, not the moment a song starts. */
    private fun watchForPlayCount(player: Player) {
        if (countedCurrent || !player.isPlaying || countJob?.isActive == true) return
        countJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val c = controller ?: return@launch
                if (!c.isPlaying) return@launch
                val t = queue.getOrNull(c.currentMediaItemIndex) ?: return@launch
                if (c.currentPosition >= playCountThresholdMs(durationMs())) {
                    countedCurrent = true
                    notePlayed(t)
                    return@launch
                }
            }
        }
    }

    private fun notePlayed(t: Track) {
        if (t.id < 0L) return
        recent = (listOf(t.id) + recent.filter { it != t.id }).take(100)
        plays = plays + (t.id to ((plays[t.id] ?: 0) + 1))
        persist()
    }

    private fun maybeRestore() {
        val c = controller ?: return
        if (restored || byId.isEmpty()) return
        restored = true
        if (c.mediaItemCount > 0) return
        viewModelScope.launch {
            val s = withContext(Dispatchers.IO) { sessionStore.load() }
            val items = s?.ids.orEmpty().mapNotNull { byId[it] }
            if (s == null || items.isEmpty()) {
                restoring = false
                return@launch
            }
            val currentId = s.ids.getOrNull(s.index)
            val idx = items.indexOfFirst { it.id == currentId }.let { if (it < 0) 0 else it }
            c.setMediaItems(items.map { it.toMediaItem() }, idx, s.positionMs)
            c.prepare()
        }
    }

    // ---------- library ----------

    fun scan() {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            userReady.await()
            val raw: List<Track>? = try {
                withContext(Dispatchers.IO) { MediaStoreRepository.loadTracks(getApplication()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Library scan failed", e)
                null
            }
            if (raw != null && raw == rawTracks && cacheOutdated) io.execute { libraryCache.save(raw) }
            if (raw != null) cacheOutdated = false
            if (raw != null && (!scanned || raw != rawTracks)) {
                setRaw(raw)
                val visible = applyEdits(raw, edits)
                byId = visible.associateBy { it.id }
                val ex = excluded
                val min = minSeconds
                val sort = sortMode
                applyLibrary(withContext(Dispatchers.Default) { LibraryBuilder.build(visible, ex, min, sort) })
                controller?.let {
                    rebuildQueue(it)
                    syncPlayer(it)
                }
                scanned = true
                io.execute { libraryCache.save(raw) }
                maybeRestore()
            } else if (raw == null && !scanned) {
                scanned = true
            }
            refreshing = false
        }
    }

    fun loadIfNeeded() {
        viewModelScope.launch {
            cacheChecked.await()
            if (!scanned || cacheOutdated) scan()
        }
    }

    private fun setRaw(raw: List<Track>) {
        rawTracks = raw
        rawById = raw.associateBy { it.id }
    }

    private fun refilter() {
        val ex = excluded
        val min = minSeconds
        val sort = sortMode
        val visible = applyEdits(rawTracks, edits)
        byId = visible.associateBy { it.id }
        viewModelScope.launch {
            applyLibrary(withContext(Dispatchers.Default) { LibraryBuilder.build(visible, ex, min, sort) })
            controller?.let {
                rebuildQueue(it)
                syncPlayer(it)
            }
        }
    }

    private fun applyLibrary(lib: LibrarySnapshot) {
        tracks = lib.tracks
        albums = lib.albums
        artists = lib.artists
        folders = lib.folders
        genres = lib.genres
        allFolders = lib.allFolders
    }

    /** Finds an artist by any name artistNames gives, whatever the case. */
    fun artistNamed(name: String): ArtistItem? {
        val key = nameKey(name)
        return artists.firstOrNull { nameKey(it.name) == key }
    }

    // ---------- playback ----------

    fun play(list: List<Track>, startIndex: Int) {
        if (list.isEmpty()) return
        withController { c ->
            val idx = startIndex.coerceIn(0, list.lastIndex)
            c.shuffleModeEnabled = false
            val same = c.mediaItemCount == list.size &&
                list.indices.all { c.getMediaItemAt(it).mediaId == list[it].id.toString() }
            if (same) {
                c.seekTo(idx, 0L)
            } else {
                c.setMediaItems(list.map { it.toMediaItem() }, idx, 0L)
                c.prepare()
            }
            c.play()
        }
    }

    fun shuffleAll(list: List<Track>) {
        if (list.isEmpty()) return
        withController { c ->
            c.shuffleModeEnabled = true
            c.setMediaItems(list.map { it.toMediaItem() }, list.indices.random(), 0L)
            c.prepare()
            c.play()
        }
    }

    fun playNext(track: Track) = playNext(listOf(track))

    fun playNext(list: List<Track>) {
        if (list.isEmpty()) return
        withController { c ->
            if (c.mediaItemCount == 0) {
                play(list, 0)
            } else {
                val at = c.currentMediaItemIndex
                val added = at + 1..at + list.size
                editQueue(c, { it.cloneAndInsert(at + 1, list.size).withNext(added, at) }) {
                    c.addMediaItems(at + 1, list.map { it.toMediaItem().asPlayNext() })
                }
            }
        }
    }

    fun addToQueue(track: Track) = addToQueue(listOf(track))

    fun addToQueue(list: List<Track>) {
        if (list.isEmpty()) return
        withController { c ->
            if (c.mediaItemCount == 0) {
                play(list, 0)
            } else {
                val end = c.mediaItemCount
                editQueue(c, { it.cloneAndInsert(end, list.size) }) { c.addMediaItems(list.map { it.toMediaItem() }) }
            }
        }
    }

    /**
     * Moves the song at queue index [from] to the turn the song at [to] has. With shuffle on that
     * changes the play order and leaves queue indices alone, so [playOrder] entries can be passed
     * straight in. The playing song keeps playing wherever it ends up.
     */
    fun moveInQueue(from: Int, to: Int) {
        withController { c ->
            val last = c.mediaItemCount - 1
            if (from == to || from !in 0..last || to !in 0..last) return@withController
            if (!c.shuffleModeEnabled) {
                c.moveMediaItem(from, to)
                return@withController
            }
            editQueue(c, { it.moved(from, to) }) {
                val args = Bundle().apply {
                    putInt(FrostSession.ARG_FROM, from)
                    putInt(FrostSession.ARG_TO, to)
                }
                val done = c.sendCustomCommand(FrostSession.MOVE, args)
                done.addListener({
                    if (runCatching { done.get().resultCode }.getOrNull() != SessionResult.RESULT_SUCCESS) {
                        expectedOrder = null
                        controller?.let(::syncOrder)
                    }
                }, ContextCompat.getMainExecutor(getApplication()))
            }
        }
    }

    fun removeFromQueue(index: Int) {
        withController { c ->
            if (index in 0 until c.mediaItemCount) {
                editQueue(c, { it.cloneAndRemove(index, index + 1) }) { c.removeMediaItem(index) }
            }
        }
    }

    /** Removes exactly the songs still to play, everything [playOrder] stands for. The playing song carries on. */
    fun clearUpNext() {
        withController { c -> c.sendCustomCommand(FrostSession.CLEAR_UP_NEXT, Bundle.EMPTY) }
    }

    /** Goes to a queue position and stays paused or playing, as it was. */
    fun skipTo(index: Int) {
        withController { c ->
            if (index !in 0 until c.mediaItemCount) return@withController
            c.seekTo(index, 0L)
            // After an error the player sits idle and a seek alone loads nothing.
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
        }
    }

    fun jumpTo(index: Int) {
        withController { c ->
            c.seekTo(index, 0L)
            c.play()
        }
    }

    fun togglePlay() {
        withController { c ->
            if (c.playWhenReady && c.playbackState != Player.STATE_ENDED) {
                c.pause()
            } else if (c.mediaItemCount == 0) {
                val available = tracks
                if (available.isNotEmpty()) {
                    c.shuffleModeEnabled = false
                    c.setMediaItems(available.map { it.toMediaItem() }, 0, 0L)
                    c.prepare()
                    c.play()
                }
            } else {
                when (c.playbackState) {
                    // After an error the player sits idle and play() alone does nothing.
                    Player.STATE_IDLE -> c.prepare()
                    Player.STATE_ENDED -> c.seekTo(c.currentTimeline.getFirstWindowIndex(c.shuffleModeEnabled), 0L)
                }
                c.play()
            }
        }
    }

    fun next() {
        withController { c -> c.seekToNextMediaItem() }
    }

    fun previous() {
        withController { c ->
            if (c.mediaItemCount == 0) return@withController
            if (c.currentPosition > 3_000L) {
                c.seekTo(c.currentMediaItemIndex, 0L)
            } else if (c.hasPreviousMediaItem()) {
                c.seekToPreviousMediaItem()
            } else {
                c.seekTo(c.currentMediaItemIndex, 0L)
            }
        }
    }

    fun seekTo(ms: Long) {
        withController { c -> c.seekTo(ms.coerceAtLeast(0L)) }
    }

    fun toggleShuffle() {
        withController { c -> c.shuffleModeEnabled = !c.shuffleModeEnabled }
    }

    fun cycleRepeat() {
        withController {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun updateSpeed(to: Float) {
        withController { it.setPlaybackSpeed(to.coerceIn(0.5f, 2f)) }
    }

    fun positionMs(): Long = controller?.currentPosition ?: 0L

    fun durationMs(): Long {
        val d = controller?.duration ?: C.TIME_UNSET
        return if (d == C.TIME_UNSET || d < 0L) 0L else d
    }

    /** The timer runs in PlaybackService so it keeps working after the app is closed. */
    fun setSleepTimer(minutes: Int) {
        sleepMinutes = minutes
        sleepEndsAt = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        withController { c ->
            c.sendCustomCommand(
                FrostSession.SET_SLEEP,
                Bundle().apply { putInt(FrostSession.ARG_MINUTES, minutes) }
            )
        }
    }

    val sleepEndOfTrack: Boolean
        get() = sleepMinutes == FrostSession.SLEEP_END_OF_TRACK

    private fun readSleep(extras: Bundle) {
        sleepEndsAt = extras.getLong(FrostSession.EXTRA_SLEEP_END_AT, 0L)
        sleepMinutes = extras.getInt(FrostSession.EXTRA_SLEEP_MINUTES, 0)
    }

    fun updateKeepPlaying(enabled: Boolean) {
        keepPlaying = enabled
        prefs().edit().putBoolean(PlaybackPrefs.KEEP_PLAYING, enabled).apply()
    }

    fun updateTheme(id: ThemeId) {
        theme = id
        // DARK_MODE is still written so a downgrade keeps the right light or dark look.
        prefs().edit().putString(PlaybackPrefs.THEME, id.key).putBoolean(PlaybackPrefs.DARK_MODE, id.dark).apply()
    }

    fun updateFilter(filter: Int) {
        songFilter = filter
    }

    // ---------- equalizer ----------

    private fun loadEq() {
        val p = prefs()
        eqOn = p.getBoolean(PlaybackPrefs.EQ_ON, false)
        bass = p.getInt(PlaybackPrefs.BASS, 0)
        val info = p.getString(PlaybackPrefs.EQ_INFO, null)
        if (info != null) {
            val parts = info.split(",", limit = 3)
            if (parts.size == 3) {
                eqMin = parts[0].toIntOrNull() ?: -1500
                eqMax = parts[1].toIntOrNull() ?: 1500
                eqFreqs = parts[2].split(";").mapNotNull { it.toIntOrNull() }
            }
        }
        val saved = p.getString(PlaybackPrefs.EQ_LEVELS, "")
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?: emptyList()
        eqLevels = List(eqFreqs.size) { saved.getOrNull(it) ?: 0 }
    }

    private fun writeLevels() {
        prefs().edit().putString(PlaybackPrefs.EQ_LEVELS, eqLevels.joinToString(",")).apply()
    }

    fun updateEqOn(on: Boolean) {
        eqOn = on
        prefs().edit().putBoolean(PlaybackPrefs.EQ_ON, on).apply()
    }

    fun updateEqBand(index: Int, level: Int) {
        if (index !in eqLevels.indices) return
        eqLevels = eqLevels.toMutableList().also { it[index] = level }
        writeLevels()
    }

    fun updateBass(strength: Int) {
        bass = strength
        prefs().edit().putInt(PlaybackPrefs.BASS, strength).apply()
    }

    fun applyEqPreset(kind: Int) {
        val n = eqFreqs.size
        if (n == 0) return
        val amp = eqMax * 6 / 10
        eqLevels = List(n) { i ->
            when (kind) {
                1 -> if (i < 2) amp else if (i == 2) amp / 3 else 0
                2 -> if (i == 0) -amp / 3 else if (i in 2..3) amp else 0
                3 -> if (i >= n - 2) amp else if (i == n - 3) amp / 3 else 0
                else -> 0
            }
        }
        writeLevels()
        if (kind != 0 && !eqOn) updateEqOn(true)
    }

    // ---------- favorites, playlists, settings ----------

    fun toggleFavorite(id: Long) {
        favorites = if (id in favorites) favorites - id else favorites + id
        persist()
    }

    fun setFavorite(ids: Set<Long>, on: Boolean) {
        favorites = if (on) favorites + ids else favorites - ids
        persist()
    }

    fun createPlaylist(name: String, firstTrackId: Long? = null): String {
        val clean = name.trim().ifEmpty { "New playlist" }
        val p = Playlist(UUID.randomUUID().toString(), clean, listOfNotNull(firstTrackId))
        playlists = playlists + p
        persist()
        return p.id
    }

    fun renamePlaylist(id: String, name: String) {
        val clean = name.trim().ifEmpty { return }
        playlists = playlists.map { if (it.id == id) it.copy(name = clean) else it }
        persist()
    }

    fun deletePlaylist(id: String) {
        playlists = playlists.filter { it.id != id }
        persist()
    }

    fun addToPlaylist(playlistId: String, trackId: Long) = addToPlaylist(playlistId, listOf(trackId))

    fun addToPlaylist(playlistId: String, trackIds: List<Long>) {
        playlists = playlists.map {
            if (it.id == playlistId) it.copy(trackIds = (it.trackIds + trackIds).distinct()) else it
        }
        persist()
    }

    fun removeFromPlaylist(playlistId: String, trackIds: Set<Long>) {
        playlists = playlists.map {
            if (it.id == playlistId) it.copy(trackIds = it.trackIds.filter { id -> id !in trackIds }) else it
        }
        persist()
    }

    fun removeFromPlaylist(playlistId: String, trackId: Long) {
        playlists = playlists.map {
            if (it.id == playlistId) it.copy(trackIds = it.trackIds.filter { id -> id != trackId }) else it
        }
        persist()
    }

    fun updateMinSeconds(seconds: Int) {
        minSeconds = seconds
        persist()
        refilter()
    }

    fun updateSort(mode: Int) {
        sortMode = mode
        persist()
        refilter()
    }

    fun setFolderHidden(path: String, hidden: Boolean) {
        excluded = if (hidden) excluded + path else excluded - path
        persist()
        refilter()
    }

    private fun persist() {
        io.execute { store.save(snapshot()) }
    }

    private fun snapshot() = UserData(favorites, playlists, excluded, minSeconds, recent, plays, sortMode, edits)

    // ---------- song info edits ----------

    /** The song as its file tags describe it, before any edit made in Frost. */
    fun originalOf(id: Long): Track? = rawById[id]

    /**
     * Corrects a song's title, artist or album inside Frost. The file itself is not changed,
     * so the edit is safe, works on every Android version and travels in backups.
     */
    fun editTrack(id: Long, title: String, artist: String, album: String) {
        val raw = rawById[id] ?: return
        fun pick(value: String, original: String) = value.trim().takeIf { it.isNotEmpty() && it != original }
        val edit = TrackEdit(pick(title, raw.title), pick(artist, raw.artist), pick(album, raw.album))
        edits = if (edit.isEmpty) edits - id else edits + (id to edit)
        persist()
        refilter()
        io.execute { lyricsRepo.forget(id) }
        if (lyricsFor == id) lyricsFor = -1L
    }

    fun resetTrack(id: Long) {
        if (id !in edits) return
        edits = edits - id
        persist()
        refilter()
        io.execute { lyricsRepo.forget(id) }
        if (lyricsFor == id) lyricsFor = -1L
    }

    // ---------- lyrics ----------

    /** Loads lyrics for [track] unless they are already showing. [force] searches again. */
    fun loadLyrics(track: Track?, force: Boolean = false) {
        if (track == null || track.id < 0L) {
            lyricsJob?.cancel()
            lyricsFor = -1L
            lyrics = LyricsState.Idle
            return
        }
        val stale = lyrics is LyricsState.Offline || lyrics is LyricsState.Disabled
        if (!force && track.id == lyricsFor && !stale) return
        lyricsFor = track.id
        lyricsJob?.cancel()
        lyrics = LyricsState.Loading
        lyricsJob = viewModelScope.launch {
            val local = withContext(Dispatchers.IO) { lyricsRepo.local(track, useCache = !force) }
            if (local != null) {
                lyrics = local.toState()
                return@launch
            }
            if (!onlineLyrics) {
                lyrics = LyricsState.Disabled
                return@launch
            }
            val result = withContext(Dispatchers.IO) { lyricsRepo.fetch(track) }
            if (lyricsFor == track.id) lyrics = result.toState()
        }
    }

    private fun LyricsResult.toState(): LyricsState = when (this) {
        is LyricsResult.Found -> LyricsState.Ready(lyrics)
        LyricsResult.Missing -> LyricsState.Missing
        is LyricsResult.Failed -> {
            Log.w(TAG, "Lyrics lookup failed", error)
            LyricsState.Offline
        }
    }

    fun updateOnlineLyrics(on: Boolean) {
        onlineLyrics = on
        prefs().edit().putBoolean(PlaybackPrefs.ONLINE_LYRICS, on).apply()
        if (on && lyrics is LyricsState.Disabled) loadLyrics(current, force = false)
    }

    fun clearLyricsCache() {
        io.execute { lyricsRepo.clear() }
        lyricsFor = -1L
    }

    // ---------- playback settings ----------

    private fun loadPlaybackPrefs() {
        val p = prefs()
        keepPlaying = p.getBoolean(PlaybackPrefs.KEEP_PLAYING, PlaybackPrefs.KEEP_PLAYING_DEFAULT)
        theme = ThemeId.fromKey(p.getString(PlaybackPrefs.THEME, null))
            ?: if (p.getBoolean(PlaybackPrefs.DARK_MODE, false)) ThemeId.NIGHT else ThemeId.FROST
        onlineLyrics = p.getBoolean(PlaybackPrefs.ONLINE_LYRICS, true)
        skipSilence = p.getBoolean(PlaybackPrefs.SKIP_SILENCE, false)
        liveGlass = p.getBoolean(PlaybackPrefs.LIVE_GLASS, strongPhone(getApplication()))
        browseBy = p.getString(PlaybackPrefs.BROWSE_BY, null)
            ?.let { name -> BrowseBy.entries.firstOrNull { it.name == name } } ?: BrowseBy.ARTISTS
        gainMode = p.getInt(PlaybackPrefs.REPLAY_GAIN, GainMode.OFF)
        fadeMs = p.getInt(PlaybackPrefs.FADE_MS, 0)
    }

    fun updateBrowseBy(by: BrowseBy) {
        browseBy = by
        prefs().edit().putString(PlaybackPrefs.BROWSE_BY, by.name).apply()
    }

    fun updateLiveGlass(on: Boolean) {
        liveGlass = on
        prefs().edit().putBoolean(PlaybackPrefs.LIVE_GLASS, on).apply()
    }

    fun updateSkipSilence(on: Boolean) {
        skipSilence = on
        prefs().edit().putBoolean(PlaybackPrefs.SKIP_SILENCE, on).apply()
    }

    fun updateGainMode(mode: Int) {
        gainMode = mode
        prefs().edit().putInt(PlaybackPrefs.REPLAY_GAIN, mode).apply()
    }

    fun updateFade(ms: Int) {
        fadeMs = ms
        prefs().edit().putInt(PlaybackPrefs.FADE_MS, ms).apply()
    }

    // ---------- backup, restore and playlist files ----------

    /** Writes favorites, playlists, play counts, edits and settings to [uri]. */
    fun exportBackup(uri: Uri, onDone: (Boolean) -> Unit) {
        val data = snapshot()
        val raw = rawById
        val settings = JSONObject()
        prefs().all.forEach { (k, v) ->
            if (k in PlaybackPrefs.BACKUP_KEYS && (v is Boolean || v is Int || v is String)) settings.put(k, v)
        }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val text = BackupCodec.encode(data, raw, settings, System.currentTimeMillis())
                    writeText(uri, text)
                    true
                } catch (e: Exception) {
                    Log.e(TAG, "Backup failed", e)
                    false
                }
            }
            onDone(ok)
        }
    }

    /**
     * Restores a backup on top of what is here. Favorites and playlists merge, play counts keep
     * the higher number, and edits only fill songs that have none. Calls back with
     * (songs matched, songs not found), or null when the file could not be read.
     */
    fun importBackup(uri: Uri, onDone: (Pair<Int, Int>?) -> Unit) {
        viewModelScope.launch {
            userReady.await()
            val library = rawTracks
            val restored = withContext(Dispatchers.IO) {
                try {
                    BackupCodec.decode(readText(uri), library)
                } catch (e: Exception) {
                    Log.e(TAG, "Restore failed", e)
                    null
                }
            }
            if (restored == null) {
                onDone(null)
                return@launch
            }
            favorites = favorites + restored.favorites
            val merged = playlists.toMutableList()
            restored.playlists.forEach { (name, ids) ->
                val at = merged.indexOfFirst { it.name.equals(name, ignoreCase = true) }
                if (at >= 0) {
                    val p = merged[at]
                    merged[at] = p.copy(trackIds = (p.trackIds + ids).distinct())
                } else {
                    merged.add(Playlist(UUID.randomUUID().toString(), name, ids))
                }
            }
            playlists = merged
            val counts = plays.toMutableMap()
            restored.plays.forEach { (id, n) -> counts[id] = maxOf(counts[id] ?: 0, n) }
            plays = counts
            recent = (recent + restored.recent).distinct().take(100)
            edits = restored.edits + edits
            excluded = excluded + restored.excluded
            restored.minSeconds?.let { minSeconds = it }
            restored.sortMode?.let { sortMode = it }
            restored.settings?.let { applySettings(it) }
            persist()
            refilter()
            onDone(restored.matched to restored.missed)
        }
    }

    private fun applySettings(o: JSONObject) {
        val clean = BackupCodec.sanitizeSettings(o)
        val editor = prefs().edit()
        PlaybackPrefs.BACKUP_KEYS.forEach { key ->
            if (!clean.has(key)) return@forEach
            when (val v = clean.get(key)) {
                is Boolean -> editor.putBoolean(key, v)
                is Int -> editor.putInt(key, v)
                is String -> editor.putString(key, v)
            }
        }
        editor.apply()
        loadPlaybackPrefs()
        loadEq()
    }

    /** Saves one playlist as an M3U file other players can open. */
    fun exportPlaylist(playlistId: String, uri: Uri, onDone: (Boolean) -> Unit) {
        val playlist = playlists.firstOrNull { it.id == playlistId } ?: return onDone(false)
        val songs = playlist.trackIds.mapNotNull { byId[it] }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val paths = MediaStoreRepository.pathsFor(getApplication(), songs.map { it.id }.toSet())
                    writeText(uri, M3u.write(songs.map { it to paths[it.id] }))
                    true
                } catch (e: Exception) {
                    Log.e(TAG, "Playlist export failed", e)
                    false
                }
            }
            onDone(ok)
        }
    }

    /** Reads an M3U or M3U8 file into a new playlist. Calls back with the number of songs found, or null. */
    fun importPlaylist(uri: Uri, onDone: (Int?) -> Unit) {
        viewModelScope.launch {
            userReady.await()
            val library = applyEdits(rawTracks, edits)
            val result = withContext(Dispatchers.IO) {
                try {
                    val entries = M3u.read(readText(uri))
                    val paths = MediaStoreRepository.pathsFor(getApplication(), null)
                    M3u.nameFromFile(displayName(uri)) to M3u.match(entries, library, paths)
                } catch (e: Exception) {
                    Log.e(TAG, "Playlist import failed", e)
                    null
                }
            }
            if (result == null) {
                onDone(null)
                return@launch
            }
            val (name, ids) = result
            if (ids.isNotEmpty()) {
                playlists = playlists + Playlist(UUID.randomUUID().toString(), name, ids)
                persist()
            }
            onDone(ids.size)
        }
    }

    private fun writeText(uri: Uri, text: String) {
        val out = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
            ?: throw java.io.IOException("Cannot open $uri")
        out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    private fun readText(uri: Uri): String {
        val input = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw java.io.IOException("Cannot open $uri")
        return input.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = stream.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > MAX_IMPORT_BYTES) throw java.io.IOException("File too large")
            }
            out.toString("UTF-8")
        }
    }

    private fun displayName(uri: Uri): String? = try {
        getApplication<Application>().contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (e: Exception) {
        null
    }

    override fun onCleared() {
        countJob?.cancel()
        lyricsJob?.cancel()
        prefs().unregisterOnSharedPreferenceChangeListener(prefsListener)
        controller?.release()
        // shutdown lets already queued saves finish.
        io.shutdown()
        super.onCleared()
    }

    companion object {
        /** More upcoming songs than anyone scrolls through, few enough to work out on every change. */
        const val MAX_PLAY_ORDER = 1_000
    }
}
