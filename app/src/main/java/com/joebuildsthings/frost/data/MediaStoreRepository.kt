package com.joebuildsthings.frost.data

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.Id3Util
import java.io.IOException

// Column names newer than minSdk. They are only read when the phone returns them.
private const val RELATIVE_PATH = "relative_path"
private const val ALBUM_ARTIST = "album_artist"
private const val GENRE = "genre"
private const val DISC_NUMBER = "disc_number"
private const val CD_TRACK_NUMBER = "cd_track_number"

object MediaStoreRepository {

    private val genreCode = Regex("""\(?(\d{1,3})(?:\)(.*))?""")

    private val siteTag = Regex(
        """\s*(\|{1,2}|\(|\[)\s*(www\.)?\S+?\.(com|net|org|ng|info|ws|co|biz)\S*\s*[)\]]?\s*$""",
        RegexOption.IGNORE_CASE
    )

    /** Strips "(www.site.com)" style download site tags. Falls back when the result is empty. */
    internal fun clean(raw: String?, fallback: String, unknown: String = "<unknown>"): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == unknown) return fallback
        val cleaned = trimmed.replace(siteTag, "").trim()
        return cleaned.ifEmpty { trimmed }
    }

    /**
     * Folder for a track. DATA is deprecated but still populated on every Android release so far,
     * and existing hidden folder settings are keyed by it, so it stays the primary source.
     * RELATIVE_PATH covers devices or volumes where DATA comes back empty.
     */
    internal fun folderOf(dataPath: String?, relativePath: String?, primaryRoot: String): String {
        if (!dataPath.isNullOrBlank()) return dataPath.substringBeforeLast('/', "")
        if (!relativePath.isNullOrBlank()) return "$primaryRoot/${relativePath.trimEnd('/')}"
        return ""
    }

    /** "3/12" and "3" both give 3. MediaStore keeps disc and CD track numbers as text. */
    internal fun leadingNumber(raw: String?): Int =
        raw?.trim()?.takeWhile { it.isDigit() }?.take(4)?.toIntOrNull() ?: 0

    /** Older ID3 tags name a genre by number, as "17", "(17)" or "(17)Rock". */
    @OptIn(UnstableApi::class)
    internal fun cleanGenre(raw: String?): String {
        val name = raw?.trim().orEmpty()
        if (name.isEmpty() || name == MediaStore.UNKNOWN_STRING) return ""
        val coded = genreCode.matchEntire(name) ?: return name
        val spelled = coded.groupValues[2].trim()
        return spelled.ifEmpty { Id3Util.resolveV1Genre(coded.groupValues[1].toInt()).orEmpty() }
    }

    /**
     * Blocking. Throws when MediaStore cannot be read at all, so a failed scan is never mistaken
     * for an empty library.
     */
    fun loadTracks(context: Context): List<Track> {
        @Suppress("DEPRECATION")
        val primaryRoot = Environment.getExternalStorageDirectory().absolutePath
        val found = ArrayList<Track>()
        var hasGenres = false
        queryAudio(context.contentResolver).use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            fun col(name: String) = c.getColumnIndex(name)
            fun text(column: Int): String? = if (column >= 0) c.getString(column) else null
            fun number(column: Int): Long = if (column >= 0) c.getLong(column) else 0L

            val titleCol = col(MediaStore.Audio.Media.TITLE)
            val artistCol = col(MediaStore.Audio.Media.ARTIST)
            val albumCol = col(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = col(MediaStore.Audio.Media.ALBUM_ID)
            val trackCol = col(MediaStore.Audio.Media.TRACK)
            val durationCol = col(MediaStore.Audio.Media.DURATION)
            @Suppress("DEPRECATION")
            val dataCol = col(MediaStore.Audio.Media.DATA)
            val addedCol = col(MediaStore.Audio.Media.DATE_ADDED)
            val yearCol = col(MediaStore.Audio.Media.YEAR)
            val relativeCol = col(RELATIVE_PATH)
            val albumArtistCol = col(ALBUM_ARTIST)
            val genreCol = col(GENRE)
            val discCol = col(DISC_NUMBER)
            val cdTrackCol = col(CD_TRACK_NUMBER)
            hasGenres = genreCol >= 0

            while (c.moveToNext()) {
                // TRACK packs both numbers: 2005 is the fifth song on disc two.
                val track = number(trackCol).toInt().coerceAtLeast(0)
                found.add(
                    Track(
                        id = c.getLong(idCol),
                        title = clean(text(titleCol), "Untitled"),
                        artist = clean(text(artistCol), UNKNOWN_ARTIST),
                        album = clean(text(albumCol), UNKNOWN_ALBUM),
                        albumId = number(albumIdCol),
                        trackNo = leadingNumber(text(cdTrackCol)).takeIf { it > 0 } ?: (track % 1000),
                        durationMs = number(durationCol),
                        folder = folderOf(text(dataCol), text(relativeCol), primaryRoot),
                        addedAt = number(addedCol),
                        albumArtist = clean(text(albumArtistCol), ""),
                        genre = cleanGenre(text(genreCol)),
                        year = leadingNumber(text(yearCol)).takeIf { it >= 1000 } ?: 0,
                        discNo = leadingNumber(text(discCol)).takeIf { it > 0 } ?: (track / 1000)
                    ).withFileNameTags()
                )
            }
        }
        if (hasGenres || found.isEmpty()) return found
        val genres = genresFromTable(context.contentResolver)
        return found.map { t -> genres[t.id]?.let { t.copy(genre = it) } ?: t }
    }

    /**
     * Phone makers ship their own MediaProvider, and one unknown column fails the whole query.
     * So ask for everything, then for whatever the phone has, then for the plain basics.
     */
    private fun queryAudio(resolver: ContentResolver): Cursor {
        @Suppress("DEPRECATION")
        val basics = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED
        )
        val extras = buildList {
            add(MediaStore.Audio.Media.YEAR)
            if (Build.VERSION.SDK_INT >= 29) add(RELATIVE_PATH)
            if (Build.VERSION.SDK_INT >= 30) {
                add(ALBUM_ARTIST)
                add(GENRE)
                add(DISC_NUMBER)
                add(CD_TRACK_NUMBER)
            }
        }
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        var failure: Exception? = null
        for (projection in listOf(basics + extras, null, basics)) {
            try {
                resolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, selection, null, null)
                    ?.let { return it }
            } catch (e: SecurityException) {
                throw e
            } catch (e: Exception) {
                failure = e
            }
        }
        throw IOException("MediaStore gave no songs", failure)
    }

    /** Before Android 11 genres live in their own table, one query per genre. */
    private fun genresFromTable(resolver: ContentResolver): Map<Long, String> {
        val out = HashMap<Long, String>()
        try {
            val names = LinkedHashMap<Long, String>()
            resolver.query(
                MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                null,
                null,
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    cleanGenre(c.getString(1)).takeIf { it.isNotEmpty() }?.let { names[c.getLong(0)] = it }
                }
            }
            names.forEach { (genreId, name) ->
                resolver.query(
                    MediaStore.Audio.Genres.Members.getContentUri("external", genreId),
                    arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                    null,
                    null,
                    null
                )?.use { c -> while (c.moveToNext()) out[c.getLong(0)] = name }
            }
        } catch (e: Exception) {
            // Songs without a genre still play. Whatever was read so far is kept.
        }
        return out
    }

    /**
     * File paths for M3U playlists, keyed by MediaStore id. [ids] limits the result, null
     * returns every song. DATA is deprecated but still filled on every Android release so far.
     */
    fun pathsFor(context: Context, ids: Set<Long>?): Map<Long, String> {
        val out = HashMap<Long, String>()
        @Suppress("DEPRECATION")
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DATA)
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            null
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                if (ids != null && id !in ids) continue
                c.getString(1)?.takeIf { it.isNotBlank() }?.let { out[id] = it }
            }
        }
        return out
    }
}
