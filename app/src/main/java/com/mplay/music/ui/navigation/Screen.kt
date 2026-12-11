package com.mplay.music.ui.navigation

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Songs : Screen("songs")
    data object Albums : Screen("albums")
    data object Artists : Screen("artists")
    data object Playlists : Screen("playlists")
    data object Favorites : Screen("favorites")
    data object NowPlaying : Screen("now_playing")
    data object FullscreenLyrics : Screen("fullscreen_lyrics")
    data object Settings : Screen("settings")
    data object AlbumDetail : Screen("album/{albumId}") {
        fun create(albumId: Long) = "album/$albumId"
    }
    data object ArtistDetail : Screen("artist/{artistName}") {
        fun create(name: String) = "artist/${Uri.encode(name)}"
    }
    data object PlaylistDetail : Screen("playlist/{playlistId}") {
        fun create(id: Long) = "playlist/$id"
    }
}

private object Uri {
    fun encode(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
}
