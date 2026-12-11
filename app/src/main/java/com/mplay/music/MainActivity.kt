package com.mplay.music

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mplay.music.data.MusicRepository
import com.mplay.music.data.Song
import com.mplay.music.lyrics.LrcParser
import com.mplay.music.lyrics.LyricLine
import com.mplay.music.player.PlaybackService
import com.mplay.music.ui.theme.MplayTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        setContent {
            MplayTheme {
                MplayApp { callback ->
                    controllerFuture?.addListener(
                        { runCatching { callback(controllerFuture!!.get()) } },
                        ContextCompat.getMainExecutor(this)
                    )
                }
            }
        }
    }
    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MplayApp(onControllerReady: ((MediaController) -> Unit) -> Unit) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val repository = remember { MusicRepository(context) }
    val prefs = remember { context.getSharedPreferences("mplay_prefs", 0) }
    var songs by remember { mutableStateOf(emptyList<Song>()) }
    var tab by remember { mutableStateOf("Songs") }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var title by remember { mutableStateOf("Nothing playing") }
    var artist by remember { mutableStateOf("Choose a song") }
    var playing by remember { mutableStateOf(false) }
    var duration by remember { mutableLongStateOf(0L) }
    var position by remember { mutableLongStateOf(0L) }
    var search by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf(emptyList<LyricLine>()) }
    var rawLyrics by remember { mutableStateOf("") }
    var syncMode by remember { mutableStateOf(true) }
    var fullscreen by remember { mutableStateOf(false) }
    var fontSize by remember { mutableFloatStateOf(prefs.getFloat("font_size", 24f)) }
    var keepScreenOn by remember { mutableStateOf(prefs.getBoolean("keep_screen_on", false)) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
    var status by remember { mutableStateOf("Allow audio access, then scan your library.") }

    val audioPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) activity?.lifecycleScope?.launch {
            songs = repository.loadSongs()
            status = if (songs.isEmpty()) "No music files found." else "${songs.size} songs found."
        } else status = "Audio permission is needed to read local music."
    }
    val lrcPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            activity?.lifecycleScope?.launch {
                val content = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                rawLyrics = content
                lyrics = LrcParser.parse(content)
                status = if (lyrics.isEmpty()) "No lyric lines found in this file." else "Lyrics imported."
                tab = "Lyrics"
            }
        }
    }

    LaunchedEffect(Unit) {
        onControllerReady { media ->
            controller = media
            media.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                    title = mediaMetadata.title?.toString() ?: "Unknown title"
                    artist = mediaMetadata.artist?.toString() ?: "Unknown artist"
                }
                override fun onPlaybackStateChanged(playbackState: Int) {
                    duration = media.duration.coerceAtLeast(0L)
                }
            })
        }
    }
    LaunchedEffect(controller) {
        while (controller != null) {
            position = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
            duration = controller?.duration?.coerceAtLeast(0L) ?: 0L
            delay(400)
        }
    }
    DisposableEffect(keepScreenOn) {
        if (keepScreenOn) activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val visibleSongs = remember(songs, search) {
        songs.filter { it.title.contains(search, true) || it.artist.contains(search, true) || it.album.contains(search, true) }
    }

    Scaffold(
        topBar = {
            if (!fullscreen) TopAppBar(
                title = { Column { Text("Mplay", fontWeight = FontWeight.Bold); Text("Offline music player", style = MaterialTheme.typography.labelSmall) } },
                actions = {
                    IconButton(onClick = {
                        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
                            activity?.lifecycleScope?.launch { songs = repository.loadSongs(); status = "${songs.size} songs found." }
                        } else permissionLauncher.launch(audioPermission)
                    }) { Icon(Icons.Default.Refresh, "Scan") }
                }
            )
        },
        bottomBar = {
            if (!fullscreen) NavigationBar {
                listOf("Songs", "Player", "Lyrics", "Settings").forEach { item ->
                    NavigationBarItem(
                        selected = tab == item, onClick = { tab = item },
                        icon = { Icon(when (item) {
                            "Songs" -> Icons.Default.LibraryMusic
                            "Player" -> Icons.Default.GraphicEq
                            "Lyrics" -> Icons.Default.Subject
                            else -> Icons.Default.Settings
                        }, contentDescription = item) },
                        label = { Text(item) }
                    )
                }
            }
        }
    ) { padding ->
        when (tab) {
            "Songs" -> Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search songs, artists, albums") },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true
                )
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                if (songs.isEmpty()) EmptyState("Your library is empty", "Tap the scan icon and allow music access.")
                else LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(visibleSongs, key = { it.id }) { song ->
                        SongRow(song, favorites.contains(song.id.toString()), onClick = {
                            val mediaItems = visibleSongs.map { item ->
                                MediaItem.Builder().setUri(item.uri).setMediaMetadata(
                                    MediaMetadata.Builder().setTitle(item.title).setArtist(item.artist).setAlbumTitle(item.album).build()
                                ).build()
                            }
                            controller?.setMediaItems(mediaItems, visibleSongs.indexOf(song), 0L)
                            controller?.prepare()
                            controller?.play()
                            tab = "Player"
                        }, onFavorite = {
                            val updated = favorites.toMutableSet()
                            if (!updated.add(song.id.toString())) updated.remove(song.id.toString())
                            favorites = updated
                            prefs.edit().putStringSet("favorites", updated).apply()
                        })
                    }
                }
            }
            "Player" -> PlayerScreen(
                title, artist, playing, position, duration,
                onPlayPause = { if (playing) controller?.pause() else controller?.play() },
                onNext = { controller?.seekToNextMediaItem() },
                onPrevious = { controller?.seekToPreviousMediaItem() },
                onSeek = { controller?.seekTo(it) }, onLyrics = { tab = "Lyrics" }
            )
            "Lyrics" -> LyricsScreen(
                lines = lyrics, rawText = rawLyrics, sync = syncMode,
                activeIndex = LrcParser.activeIndex(lyrics, position),
                fontSize = fontSize, fullscreen = fullscreen,
                onMode = { syncMode = !syncMode },
                onImport = { lrcPicker.launch(arrayOf("text/*", "application/octet-stream")) },
                onSeek = { controller?.seekTo(it) },
                onFullscreen = { fullscreen = !fullscreen },
                onFontSize = { fontSize = it; prefs.edit().putFloat("font_size", it).apply() },
                onBack = { tab = "Player" }
            )
            else -> SettingsScreen(
                fontSize, keepScreenOn,
                onFontSize = { fontSize = it; prefs.edit().putFloat("font_size", it).apply() },
                onKeepScreenOn = { keepScreenOn = it; prefs.edit().putBoolean("keep_screen_on", it).apply() },
                onScan = {
                    if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) {
                        activity?.lifecycleScope?.launch { songs = repository.loadSongs(); status = "${songs.size} songs found." }
                    } else permissionLauncher.launch(audioPermission)
                },
                onImport = { lrcPicker.launch(arrayOf("text/*", "application/octet-stream")) }
            )
        }
    }
}

@Composable
private fun SongRow(song: Song, favorite: Boolean, onClick: () -> Unit, onFavorite: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Default.MusicNote, null, Modifier.padding(14.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text("${song.artist} • ${song.album}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onFavorite) {
            Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite",
                tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyState(title: String, description: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.LibraryMusic, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PlayerScreen(
    title: String, artist: String, playing: Boolean, position: Long, duration: Long,
    onPlayPause: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit,
    onSeek: (Long) -> Unit, onLyrics: () -> Unit
) {
    var slider by remember(position) { mutableFloatStateOf(position.toFloat()) }
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Surface(Modifier.fillMaxWidth().aspectRatio(1f), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(28.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Album, null, Modifier.size(112.dp), tint = MaterialTheme.colorScheme.primary) }
        }
        Spacer(Modifier.height(28.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Slider(
            value = if (duration > 0) slider.coerceIn(0f, duration.toFloat()) else 0f,
            onValueChange = { slider = it }, onValueChangeFinished = { onSeek(slider.toLong()) },
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position), style = MaterialTheme.typography.labelSmall)
            Text(formatTime(duration), style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, Modifier.size(38.dp)) }
            FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(68.dp)) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, Modifier.size(36.dp))
            }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, Modifier.size(38.dp)) }
        }
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = onLyrics) { Icon(Icons.Default.Subject, null); Spacer(Modifier.width(8.dp)); Text("Open lyrics") }
    }
}

@Composable
private fun LyricsScreen(
    lines: List<LyricLine>, rawText: String, sync: Boolean, activeIndex: Int,
    fontSize: Float, fullscreen: Boolean, onMode: () -> Unit, onImport: () -> Unit,
    onSeek: (Long) -> Unit, onFullscreen: () -> Unit, onFontSize: (Float) -> Unit, onBack: () -> Unit
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var manualScroll by remember { mutableStateOf(false) }
    LaunchedEffect(activeIndex, sync, manualScroll) {
        if (sync && !manualScroll && activeIndex >= 0) listState.animateScrollToItem(activeIndex)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = if (fullscreen) 10.dp else 16.dp)) {
        if (!fullscreen) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Lyrics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onImport) { Icon(Icons.Default.FileOpen, "Import lyrics") }
                IconButton(onClick = onFullscreen) { Icon(Icons.Default.Fullscreen, "Fullscreen") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = sync, onClick = { if (!sync) onMode() }, label = { Text("Synced") })
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = !sync, onClick = { if (sync) onMode() }, label = { Text("Static") })
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { manualScroll = false }) { Icon(Icons.Default.CenterFocusStrong, "Follow lyrics") }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onFullscreen) { Icon(Icons.Default.FullscreenExit, "Exit fullscreen") }
            }
        }
        val display = if (lines.isNotEmpty()) lines else rawText.lines().filter { it.isNotBlank() }.map { LyricLine(null, it) }
        if (display.isEmpty()) EmptyState("Lyrics not available", "Import an LRC or text file using the file icon.")
        else LazyColumn(
            state = listState, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            itemsIndexed(display) { index, line ->
                Text(
                    line.text,
                    modifier = Modifier.fillMaxWidth().clickable {
                        line.timeMs?.let(onSeek)
                        manualScroll = true
                    }.padding(vertical = 12.dp, horizontal = 12.dp),
                    fontSize = fontSize.sp, lineHeight = (fontSize * 1.45f).sp,
                    textAlign = TextAlign.Center,
                    fontWeight = if (sync && index == activeIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (sync && index == activeIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!fullscreen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Text size", style = MaterialTheme.typography.labelMedium)
                Slider(value = fontSize, onValueChange = onFontSize, valueRange = 16f..38f)
                Text(fontSize.toInt().toString(), style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Back to player") }
        }
    }
}

@Composable
private fun SettingsScreen(
    fontSize: Float, keepScreenOn: Boolean, onFontSize: (Float) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit, onScan: () -> Unit, onImport: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text("Lyrics", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text("Default text size: ${fontSize.toInt()} sp")
        Slider(value = fontSize, onValueChange = onFontSize, valueRange = 16f..38f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Keep screen on")
                Text("Prevent screen timeout while reading lyrics.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = keepScreenOn, onCheckedChange = onKeepScreenOn)
        }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Text("Library", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        OutlinedButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Scan music library") }
        OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FileOpen, null); Spacer(Modifier.width(8.dp)); Text("Import lyrics file") }
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Text("Mplay", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text("Version 1.0.0")
        Text("Offline music player for Android 12 and newer.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
private fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
    return "%d:%02d".format(total / 60, total % 60)
}
