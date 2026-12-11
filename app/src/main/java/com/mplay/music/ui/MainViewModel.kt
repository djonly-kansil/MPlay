package com.mplay.music.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mplay.music.MplayApplication
import com.mplay.music.domain.model.Album
import com.mplay.music.domain.model.Artist
import com.mplay.music.domain.model.Lyrics
import com.mplay.music.domain.model.Playlist
import com.mplay.music.domain.model.RepeatMode
import com.mplay.music.domain.model.Song
import com.mplay.music.domain.model.SortOrder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MplayApplication
    private val musicRepo = app.musicRepository
    private val playlistRepo = app.playlistRepository
    private val settings = app.settingsDataStore
    private val lyricsLoader = app.lyricsLoader
    val player = app.playerController

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _albums = MutableStateFlow<List<Album>>(emptyList())
    val albums: StateFlow<List<Album>> = _albums.asStateFlow()

    private val _artists = MutableStateFlow<List<Artist>>(emptyList())
    val artists: StateFlow<List<Artist>> = _artists.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _lyrics = MutableStateFlow(Lyrics.EMPTY)
    val lyrics: StateFlow<Lyrics> = _lyrics.asStateFlow()

    private val _manualLrcUri = MutableStateFlow<Uri?>(null)

    private val _hasPermission = MutableStateFlow(false)
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    val playlists: StateFlow<List<Playlist>> = playlistRepo.getAllPlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteIds: StateFlow<List<Long>> = playlistRepo.getFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sortOrder = settings.sortOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SortOrder.TITLE)

    val lyricsFontSize = settings.lyricsFontSize
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 22f)

    val lyricsLineSpacing = settings.lyricsLineSpacing
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.4f)

    val autoScroll = settings.autoScroll
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val keepScreenOn = settings.keepScreenOn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val lyricsSyncDefault = settings.lyricsSyncDefault
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private var progressJob: Job? = null

    init {
        player.connect {
            startProgressUpdater()
        }
    }

    fun setPermissionGranted(granted: Boolean) {
        _hasPermission.value = granted
        if (granted) refreshLibrary()
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val order = sortOrder.value
                val loaded = musicRepo.loadSongs(order)
                _songs.value = loaded
                _albums.value = musicRepo.getAlbums(loaded)
                _artists.value = musicRepo.getArtists(loaded)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun filteredSongs(): List<Song> {
        return musicRepo.searchSongs(_songs.value, _searchQuery.value)
    }

    fun playSong(song: Song, queue: List<Song> = _songs.value) {
        val index = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        player.setQueue(queue, index)
        loadLyricsFor(song)
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        player.setQueue(songs, startIndex)
        loadLyricsFor(songs[startIndex])
    }

    fun loadLyricsFor(song: Song) {
        viewModelScope.launch {
            _lyrics.value = lyricsLoader.loadLyrics(song, _manualLrcUri.value)
        }
    }

    fun setManualLrc(uri: Uri?) {
        _manualLrcUri.value = uri
        player.currentSong.value?.let { loadLyricsFor(it) }
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            val currently = favoriteIds.value.contains(song.id)
            playlistRepo.toggleFavorite(song.id, currently)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            playlistRepo.createPlaylist(name)
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        viewModelScope.launch {
            playlistRepo.renamePlaylist(id, name)
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            playlistRepo.deletePlaylist(id)
        }
    }

    fun addToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            playlistRepo.addSongToPlaylist(playlistId, songId)
        }
    }

    fun removeFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            playlistRepo.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun getSongsForPlaylist(playlistId: Long, onResult: (List<Song>) -> Unit) {
        viewModelScope.launch {
            playlistRepo.getSongIdsInPlaylist(playlistId).collect { ids ->
                onResult(playlistRepo.filterSongsByIds(_songs.value, ids))
            }
        }
    }

    fun favoriteSongs(): List<Song> {
        return playlistRepo.filterSongsByIds(_songs.value, favoriteIds.value)
    }

    // Settings
    fun setLyricsFontSize(v: Float) = viewModelScope.launch { settings.setLyricsFontSize(v) }
    fun setLyricsLineSpacing(v: Float) = viewModelScope.launch { settings.setLyricsLineSpacing(v) }
    fun setAutoScroll(v: Boolean) = viewModelScope.launch { settings.setAutoScroll(v) }
    fun setKeepScreenOn(v: Boolean) = viewModelScope.launch { settings.setKeepScreenOn(v) }
    fun setLyricsSyncDefault(v: Boolean) = viewModelScope.launch { settings.setLyricsSyncDefault(v) }
    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch {
            settings.setSortOrder(order)
            refreshLibrary()
        }
    }

    private fun startProgressUpdater() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                player.updateProgress()
                delay(500)
            }
        }
    }

    override fun onCleared() {
        progressJob?.cancel()
        player.disconnect()
        super.onCleared()
    }
}
