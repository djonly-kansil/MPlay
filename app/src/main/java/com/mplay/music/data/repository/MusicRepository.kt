package com.mplay.music.data.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.mplay.music.domain.model.Album
import com.mplay.music.domain.model.Artist
import com.mplay.music.domain.model.Song
import com.mplay.music.domain.model.SortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MusicRepository(private val context: Context) {

    suspend fun loadSongs(sortOrder: SortOrder = SortOrder.TITLE): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sort = when (sortOrder) {
            SortOrder.TITLE -> "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            SortOrder.ARTIST -> "${MediaStore.Audio.Media.ARTIST} COLLATE NOCASE ASC"
            SortOrder.ALBUM -> "${MediaStore.Audio.Media.ALBUM} COLLATE NOCASE ASC"
            SortOrder.DURATION -> "${MediaStore.Audio.Media.DURATION} ASC"
        }

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sort
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                songs.add(
                    Song(
                        id = id,
                        title = cursor.getString(titleCol) ?: "",
                        artist = cursor.getString(artistCol) ?: "",
                        album = cursor.getString(albumCol) ?: "",
                        albumId = cursor.getLong(albumIdCol),
                        duration = cursor.getLong(durationCol),
                        uri = uri,
                        path = cursor.getString(dataCol),
                        dateAdded = cursor.getLong(dateCol)
                    )
                )
            }
        }
        songs
    }

    fun getAlbumArtUri(albumId: Long): Uri {
        return ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"),
            albumId
        )
    }

    suspend fun getAlbums(songs: List<Song>): List<Album> = withContext(Dispatchers.Default) {
        songs.groupBy { it.albumId to it.album }
            .map { (key, list) ->
                Album(
                    id = key.first,
                    name = key.second.ifBlank { "Unknown Album" },
                    artist = list.firstOrNull()?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist",
                    songCount = list.size,
                    albumArtUri = getAlbumArtUri(key.first).toString()
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun getArtists(songs: List<Song>): List<Artist> = withContext(Dispatchers.Default) {
        songs.groupBy { it.artist.ifBlank { "Unknown Artist" } }
            .map { (name, list) ->
                Artist(
                    name = name,
                    songCount = list.size,
                    albumCount = list.map { it.albumId }.distinct().size
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun searchSongs(songs: List<Song>, query: String): List<Song> {
        if (query.isBlank()) return songs
        val q = query.lowercase()
        return songs.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }
}
