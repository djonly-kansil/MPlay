package com.mplay.music.domain.model

data class Playlist(
    val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class PlaylistSong(
    val playlistId: Long,
    val songId: Long,
    val position: Int = 0
)
