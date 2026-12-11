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
) {
    val artworkUri: Uri
        get() = Uri.parse("content://media/external/audio/albumart/$albumId")

    fun baseName(): String = displayName.substringBeforeLast('.').trim()

    fun toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_DISPLAY_NAME, displayName)
            putLong(EXTRA_ALBUM_ID, albumId)
        }
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(meta)
            .build()
    }

    companion object {
        const val EXTRA_DISPLAY_NAME = "display_name"
        const val EXTRA_ALBUM_ID = "album_id"
    }
}
