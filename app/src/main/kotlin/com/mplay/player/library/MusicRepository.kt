package com.mplay.player.library

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore

object MusicRepository {
    fun load(context: Context): List<Song> {
        val songs = ArrayList<Song>(128)
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE LOCALIZED ASC"
        try {
            context.contentResolver.query(collection, projection, selection, null, sort)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: name.substringBeforeLast('.')
                    songs += Song(
                        id = id,
                        title = title,
                        artist = clean(cursor.getString(artistCol)),
                        album = clean(cursor.getString(albumCol)),
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        contentUri = ContentUris.withAppendedId(collection, id),
                        albumId = cursor.getLong(albumIdCol),
                        displayName = name,
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return songs
        }
        return songs
    }

    private fun clean(value: String?): String {
        val v = value?.trim().orEmpty()
        if (v.isEmpty() || v.equals("<unknown>", true) || v.equals("unknown", true)) return ""
        return v
    }
}
