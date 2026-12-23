package com.joebuildsthings.frost.playback

import android.content.ContentUris
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import com.joebuildsthings.frost.data.Track

private val ALBUM_ART_BASE: Uri = Uri.parse("content://media/external/audio/albumart")

fun albumArtUri(albumId: Long): Uri = ContentUris.withAppendedId(ALBUM_ART_BASE, albumId)

fun audioUriFor(id: Long): Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

/**
 * Builds the MediaItem for a track. Controllers send items without a URI and the service
 * resolves it from the numeric media id, see PlaybackService.onAddMediaItems.
 */
@OptIn(UnstableApi::class)
fun Track.toMediaItem(withUri: Boolean = false): MediaItem {
    val meta = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        .setExtras(Bundle().apply { putLong(FrostSession.EXTRA_ALBUM_ID, albumId) })
    if (albumId > 0L) meta.setArtworkUri(albumArtUri(albumId))
    val builder = MediaItem.Builder()
        .setMediaId(id.toString())
        .setMediaMetadata(meta.build())
    if (withUri) builder.setUri(audioUriFor(id))
    return builder.build()
}

/** A bare item for an id the library cache does not know. ExoPlayer reads the tags from the file. */
fun bareMediaItem(id: Long): MediaItem =
    MediaItem.Builder().setMediaId(id.toString()).setUri(audioUriFor(id)).build()

fun MediaItem.albumIdOrZero(): Long {
    mediaMetadata.extras?.getLong(FrostSession.EXTRA_ALBUM_ID, 0L)?.let { if (it > 0L) return it }
    return mediaMetadata.artworkUri?.lastPathSegment?.toLongOrNull() ?: 0L
}

/** Marks a song so the service plays it next even when shuffle is on. */
fun MediaItem.asPlayNext(): MediaItem = buildUpon()
    .setRequestMetadata(
        requestMetadata.buildUpon()
            .setExtras(Bundle().apply { putBoolean(FrostSession.EXTRA_PLAY_NEXT, true) })
            .build()
    )
    .build()

internal fun MediaItem.isPlayNext(): Boolean =
    requestMetadata.extras?.getBoolean(FrostSession.EXTRA_PLAY_NEXT, false) == true

internal fun MediaItem.withoutPlayNext(): MediaItem =
    if (isPlayNext()) buildUpon().setRequestMetadata(MediaItem.RequestMetadata.EMPTY).build() else this
