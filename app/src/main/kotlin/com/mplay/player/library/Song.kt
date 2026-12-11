package com.mplay.player.library

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri,
    val albumId: Long,
    val displayName: String,
    val folderKey: String = "",
) {
    val artworkUri: Uri?
        get() = if (albumId > 0L) Uri.parse("content://media/external/audio/albumart/$albumId") else null

    fun baseName(): String = displayName.substringBeforeLast('.').trim()

    fun storageKey(): String = contentUri.toString()

    fun toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_DISPLAY_NAME, displayName)
            putLong(EXTRA_ALBUM_ID, albumId)
            putString(EXTRA_CONTENT_URI, contentUri.toString())
            putString(EXTRA_FOLDER_KEY, folderKey)
        }
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setExtras(extras)
        artworkUri?.let { metaBuilder.setArtworkUri(it) }
        return MediaItem.Builder()
            .setMediaId(storageKey())
            .setUri(contentUri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    companion object {
        const val EXTRA_DISPLAY_NAME = "display_name"
        const val EXTRA_ALBUM_ID = "album_id"
        const val EXTRA_CONTENT_URI = "content_uri"
        const val EXTRA_FOLDER_KEY = "folder_key"
    }
}
