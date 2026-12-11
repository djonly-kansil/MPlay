package com.mplay.music

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mplay.music.ui.MainViewModel
import com.mplay.music.ui.components.MiniPlayer
import com.mplay.music.ui.library.*
import com.mplay.music.ui.lyrics.FullscreenLyricsScreen
import com.mplay.music.ui.navigation.Screen
import com.mplay.music.ui.player.NowPlayingScreen
import com.mplay.music.ui.settings.SettingsScreen
import com.mplay.music.ui.theme.Accent
import com.mplay.music.ui.theme.MplayTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            MplayTheme {
                val vm: MainViewModel = viewModel()
                val navController = rememberNavController()

                // Permission
                val permissions = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.READ_MEDIA_AUDIO)
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        add(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                }.toTypedArray()

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { result ->
                    val granted = result.values.any { it }
                    vm.setPermissionGranted(granted)
                }

                val lrcPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument()
                ) { uri ->
                    uri?.let { vm.setManualLrc(it) }
                }

                LaunchedEffect(Unit) {
                    val allGranted = permissions.all {
                        ContextCompat.checkSelfPermission(this@MainActivity, it) == PackageManager.PERMISSION_GRANTED
                    }
                    if (allGranted) {
                        vm.setPermissionGranted(true)
                    } else {
                        permissionLauncher.launch(permissions)
                    }
                }

                val currentSong by vm.player.currentSong.collectAsState()
                val isPlaying by vm.player.isPlaying.collectAsState()
                val position by vm.player.position.collectAsState()
                val duration by vm.player.duration.collectAsState()
                val shuffle by vm.player.shuffle.collectAsState()
                val repeatMode by vm.player.repeatMode.collectAsState()
                val songs by vm.songs.collectAsState()
                val albums by vm.albums.collectAsState()
                val artists by vm.artists.collectAsState()
                val playlists by vm.playlists.collectAsState()
                val favoriteIds by vm.favoriteIds.collectAsState()
                val lyrics by vm.lyrics.collectAsState()
                val isLoading by vm.isLoading.collectAsState()
                val searchQuery by vm.searchQuery.collectAsState()
                val fontSize by vm.lyricsFontSize.collectAsState()
                val lineSpacing by vm.lyricsLineSpacing.collectAsState()
                val autoScroll by vm.autoScroll.collectAsState()
                val keepScreenOn by vm.keepScreenOn.collectAsState()
                val lyricsSyncDefault by vm.lyricsSyncDefault.collectAsState()
                val sortOrder by vm.sortOrder.collectAsState()

                var syncMode by remember { mutableStateOf(true) }
                LaunchedEffect(lyricsSyncDefault) { syncMode = lyricsSyncDefault }

                // Keep screen on when fullscreen lyrics
                val navBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStack?.destination?.route
                val isFullscreen = currentRoute == Screen.FullscreenLyrics.route

                LaunchedEffect(isFullscreen, keepScreenOn) {
                    if (isFullscreen && keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        hideSystemBars()
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        showSystemBars()
                    }
                }

                val showBottomBar = currentRoute in listOf(
                    Screen.Songs.route, Screen.Albums.route, Screen.Artists.route,
                    Screen.Playlists.route, Screen.Favorites.route, Screen.Settings.route
                )
                val showMiniPlayer = currentSong != null &&
                    currentRoute != Screen.NowPlaying.route &&
                    currentRoute != Screen.FullscreenLyrics.route

                Scaffold(
                    containerColor = Color.Black,
                    bottomBar = {
                        Column {
                            if (showMiniPlayer) {
                                MiniPlayer(
                                    song = currentSong,
                                    isPlaying = isPlaying,
                                    progress = if (duration > 0) position.toFloat() / duration else 0f,
                                    onPlayPause = { vm.player.togglePlayPause() },
                                    onClick = { navController.navigate(Screen.NowPlaying.route) }
                                )
                            }
                            if (showBottomBar) {
                                NavigationBar(containerColor = Color(0xFF121212)) {
                                    bottomItems.forEach { item ->
                                        NavigationBarItem(
                                            selected = currentRoute == item.route,
                                            onClick = {
                                                navController.navigate(item.route) {
                                                    popUpTo(Screen.Songs.route) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = Accent,
                                                selectedTextColor = Accent,
                                                indicatorColor = Color(0xFF2A2A00),
                                                unselectedIconColor = Color.Gray,
                                                unselectedTextColor = Color.Gray
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Songs.route,
                        modifier = Modifier.padding(padding)
                    ) {
                        composable(Screen.Songs.route) {
                            SongsScreen(
                                songs = vm.filteredSongs(),
                                currentSongId = currentSong?.id,
                                favoriteIds = favoriteIds.toSet(),
                                isLoading = isLoading,
                                searchQuery = searchQuery,
                                onSearchChange = vm::setSearchQuery,
                                onSongClick = { vm.playSong(it) },
                                onFavoriteClick = { vm.toggleFavorite(it) },
                                onRefresh = { vm.refreshLibrary() }
                            )
                        }
                        composable(Screen.Albums.route) {
                            AlbumsScreen(albums) { album ->
                                val albumSongs = songs.filter { it.albumId == album.id }
                                if (albumSongs.isNotEmpty()) vm.playSongs(albumSongs)
                            }
                        }
                        composable(Screen.Artists.route) {
                            ArtistsScreen(artists) { artist ->
                                val artistSongs = songs.filter { it.artist == artist.name }
                                if (artistSongs.isNotEmpty()) vm.playSongs(artistSongs)
                            }
                        }
                        composable(Screen.Playlists.route) {
                            PlaylistsScreen(
                                playlists = playlists,
                                onPlaylistClick = { pl ->
                                    vm.getSongsForPlaylist(pl.id) { list ->
                                        if (list.isNotEmpty()) vm.playSongs(list)
                                    }
                                },
                                onCreatePlaylist = { vm.createPlaylist(it) },
                                onDeletePlaylist = { vm.deletePlaylist(it) }
                            )
                        }
                        composable(Screen.Favorites.route) {
                            FavoritesScreen(
                                songs = vm.favoriteSongs(),
                                currentSongId = currentSong?.id,
                                onSongClick = { vm.playSong(it, vm.favoriteSongs()) },
                                onFavoriteClick = { vm.toggleFavorite(it) }
                            )
                        }
                        composable(Screen.Settings.route) {
                            SettingsScreen(
                                lyricsSyncDefault = lyricsSyncDefault,
                                fontSize = fontSize,
                                lineSpacing = lineSpacing,
                                autoScroll = autoScroll,
                                keepScreenOn = keepScreenOn,
                                sortOrder = sortOrder,
                                onLyricsSyncDefault = vm::setLyricsSyncDefault,
                                onFontSize = vm::setLyricsFontSize,
                                onLineSpacing = vm::setLyricsLineSpacing,
                                onAutoScroll = vm::setAutoScroll,
                                onKeepScreenOn = vm::setKeepScreenOn,
                                onSortOrder = vm::setSortOrder,
                                onRefreshLibrary = { vm.refreshLibrary() }
                            )
                        }
                        composable(Screen.NowPlaying.route) {
                            NowPlayingScreen(
                                song = currentSong,
                                isPlaying = isPlaying,
                                position = position,
                                duration = duration,
                                shuffle = shuffle,
                                repeatMode = repeatMode,
                                isFavorite = currentSong?.id in favoriteIds,
                                onBack = { navController.popBackStack() },
                                onPlayPause = { vm.player.togglePlayPause() },
                                onNext = { vm.player.seekToNext() },
                                onPrevious = { vm.player.seekToPrevious() },
                                onSeek = { vm.player.seekTo(it) },
                                onShuffle = { vm.player.setShuffle(!shuffle) },
                                onRepeat = { vm.player.cycleRepeatMode() },
                                onFavorite = { currentSong?.let { vm.toggleFavorite(it) } },
                                onOpenLyrics = {
                                    currentSong?.let { vm.loadLyricsFor(it) }
                                    navController.navigate(Screen.FullscreenLyrics.route)
                                }
                            )
                        }
                        composable(Screen.FullscreenLyrics.route) {
                            FullscreenLyricsScreen(
                                song = currentSong,
                                lyrics = lyrics,
                                isPlaying = isPlaying,
                                position = position,
                                duration = duration,
                                shuffle = shuffle,
                                repeatMode = repeatMode,
                                fontSize = fontSize,
                                lineSpacing = lineSpacing,
                                autoScrollEnabled = autoScroll,
                                syncMode = syncMode,
                                onSyncModeChange = { syncMode = it },
                                onBack = { navController.popBackStack() },
                                onPlayPause = { vm.player.togglePlayPause() },
                                onNext = { vm.player.seekToNext() },
                                onPrevious = { vm.player.seekToPrevious() },
                                onSeek = { vm.player.seekTo(it) },
                                onShuffle = { vm.player.setShuffle(!shuffle) },
                                onRepeat = { vm.player.cycleRepeatMode() },
                                onPickLrc = {
                                    lrcPicker.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun showSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

private val bottomItems = listOf(
    BottomItem(Screen.Songs.route, "Songs", Icons.Filled.MusicNote),
    BottomItem(Screen.Albums.route, "Albums", Icons.Filled.LibraryMusic),
    BottomItem(Screen.Artists.route, "Artists", Icons.Filled.Person),
    BottomItem(Screen.Playlists.route, "Playlists", Icons.Filled.QueueMusic),
    BottomItem(Screen.Favorites.route, "Favorites", Icons.Filled.Favorite),
    BottomItem(Screen.Settings.route, "Settings", Icons.Filled.Settings)
)
