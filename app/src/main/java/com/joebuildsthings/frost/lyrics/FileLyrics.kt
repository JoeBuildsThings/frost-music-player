package com.joebuildsthings.frost.lyrics

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import com.joebuildsthings.frost.data.Track
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * Lyrics that came with the music: an .lrc file next to the song, then the song's own tags.
 * Nothing leaves the phone. Blocking, and any trouble simply means there are no lyrics.
 */
internal class FileLyrics(private val context: Context) {

    fun find(track: Track): Lyrics? = sidecar(track) ?: embedded(track)

    private fun sidecar(track: Track): Lyrics? = try {
        songPath(track.id)
            ?.let { path -> sidecarPaths(path).ifEmpty { null } }
            ?.let { paths -> openSidecar(paths) }
            ?.use { it.readUpTo(EmbeddedLyrics.MAX_BYTES) }
            ?.let { EmbeddedLyrics.fromText(EmbeddedLyrics.decodeFile(it)) }
            ?.copy(origin = LyricsOrigin.FILE)
    } catch (e: Exception) {
        null
    }

    @Suppress("DEPRECATION")
    private fun songPath(id: Long): String? = context.contentResolver.query(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        arrayOf(MediaStore.Audio.Media.DATA),
        "${MediaStore.Audio.Media._ID} = ?",
        arrayOf(id.toString()),
        null
    )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

    /**
     * Android 11 and newer index .lrc files as subtitles, and the music permission covers those,
     * but only through MediaStore: opening the path directly is refused. Before Android 10 the
     * path works. Android 10 itself mostly hides them, and then the song has no sidecar.
     */
    @Suppress("DEPRECATION")
    private fun openSidecar(paths: List<String>): InputStream? {
        if (Build.VERSION.SDK_INT < 29) {
            return paths.map(::File).firstOrNull { it.isFile && it.canRead() }?.inputStream()
        }
        val files = MediaStore.Files.getContentUri("external")
        val id = context.contentResolver.query(
            files,
            arrayOf(MediaStore.Files.FileColumns._ID),
            "${MediaStore.Files.FileColumns.DATA} IN (${paths.joinToString(",") { "?" }})",
            paths.toTypedArray(),
            null
        )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null } ?: return null
        return context.contentResolver.openInputStream(ContentUris.withAppendedId(files, id))
    }

    /** Media3 is the same reader that plays the song, so whatever plays can be read here. */
    @OptIn(UnstableApi::class)
    @Suppress("DEPRECATION") // The replacement is a separate library that adds nothing for this.
    private fun embedded(track: Track): Lyrics? = try {
        androidx.media3.exoplayer.MetadataRetriever.Builder(context, MediaItem.fromUri(track.uri)).build().use { reader ->
            val pending = reader.retrieveTrackGroups()
            try {
                val groups = pending.get(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                val tags = ArrayList<Metadata.Entry>()
                for (g in 0 until groups.length) {
                    val group = groups.get(g)
                    for (f in 0 until group.length) {
                        val metadata = group.getFormat(f).metadata ?: continue
                        for (i in 0 until metadata.length()) tags.add(metadata.get(i))
                    }
                }
                EmbeddedLyrics.fromTags(tags)
            } finally {
                // The reader lets go of the file only once every request has ended.
                pending.cancel(true)
            }
        }
    } catch (e: Exception) {
        null
    }

    companion object {
        /** Tags take milliseconds to read. This only stops a broken file or a stuck memory card. */
        private const val READ_TIMEOUT_MS = 1_000L

        /** Same folder, same name. Nothing else is ever opened. */
        fun sidecarPaths(songPath: String): List<String> {
            val name = songPath.substringAfterLast('/')
            if (!songPath.startsWith('/') || '.' !in name.drop(1)) return emptyList()
            val base = songPath.substringBeforeLast('.')
            return listOf("$base.lrc", "$base.LRC")
        }
    }
}
