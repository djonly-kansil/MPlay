package com.mplay.music

import android.app.Application
import com.mplay.music.data.local.MplayDatabase
import com.mplay.music.data.local.SettingsDataStore
import com.mplay.music.data.repository.MusicRepository
import com.mplay.music.data.repository.PlaylistRepository
import com.mplay.music.lyrics.LyricsLoader
import com.mplay.music.player.PlayerController

class MplayApplication : Application() {

    lateinit var database: MplayDatabase
        private set
    lateinit var musicRepository: MusicRepository
        private set
    lateinit var playlistRepository: PlaylistRepository
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var lyricsLoader: LyricsLoader
        private set
    lateinit var playerController: PlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        database = MplayDatabase.getInstance(this)
        musicRepository = MusicRepository(this)
        playlistRepository = PlaylistRepository(database.playlistDao())
        settingsDataStore = SettingsDataStore(this)
        lyricsLoader = LyricsLoader(this)
        playerController = PlayerController(this)
    }
}
