package com.mplay.music.data.repository

import com.mplay.music.data.local.FavoriteEntity
import com.mplay.music.data.local.PlaylistDao
import com.mplay.music.data.local.PlaylistEntity
import com.mplay.music.data.local.PlaylistSongEntity
import com.mplay.music.domain.model.Playlist
import com.mplay.music.domain.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlaylistRepository(private val dao: PlaylistDao) {

    fun getAllPlaylists(): Flow<List<Playlist>> =
        dao.getAllPlaylists().map { list ->
            list.map { Playlist(it.id, it.name, it.createdAt) }
        }

    suspend fun createPlaylist(name: String): Long {
        return dao.insertPlaylist(PlaylistEntity(name = name))
    }

    suspend fun renamePlaylist(id: Long, newName: String) {
        val existing = dao.getPlaylist(id) ?: return
        dao.updatePlaylist(existing.copy(name = newName))
    }

    suspend fun deletePlaylist(id: Long) {
        dao.clearPlaylistSongs(id)
        dao.deletePlaylist(id)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        val current = dao.getSongIdsInPlaylistOnce(playlistId)
        if (songId !in current) {
            dao.insertPlaylistSong(
                PlaylistSongEntity(playlistId, songId, current.size)
            )
        }
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    fun getSongIdsInPlaylist(playlistId: Long): Flow<List<Long>> =
        dao.getSongIdsInPlaylist(playlistId)

    fun getFavoriteIds(): Flow<List<Long>> = dao.getFavoriteIds()

    fun isFavorite(songId: Long): Flow<Boolean> = dao.isFavorite(songId)

    suspend fun toggleFavorite(songId: Long, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeFavorite(songId)
        } else {
            dao.addFavorite(FavoriteEntity(songId))
        }
    }

    fun filterSongsByIds(allSongs: List<Song>, ids: List<Long>): List<Song> {
        val idSet = ids.toSet()
        return allSongs.filter { it.id in idSet }
            .sortedBy { ids.indexOf(it.id) }
    }
}
