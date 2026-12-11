package com.mplay.music.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mplay.music.domain.model.Album
import com.mplay.music.domain.model.Artist
import com.mplay.music.domain.model.Playlist
import com.mplay.music.domain.model.Song
import com.mplay.music.ui.components.AlbumArtPlaceholder
import com.mplay.music.ui.components.EmptyLibraryState
import com.mplay.music.ui.components.SongListItem
import com.mplay.music.ui.theme.Accent

@Composable
fun SongsScreen(
    songs: List<Song>,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    isLoading: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSongClick: (Song) -> Unit,
    onFavoriteClick: (Song) -> Unit,
    onRefresh: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            placeholder = { Text("Search songs, artists, albums") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Accent,
                unfocusedBorderColor = Color.DarkGray,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Accent
            )
        )

        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
            songs.isEmpty() -> EmptyLibraryState(onRefresh)
            else -> LazyColumn {
                items(songs, key = { it.id }) { song ->
                    SongListItem(
                        song = song,
                        isPlaying = song.id == currentSongId,
                        isFavorite = song.id in favoriteIds,
                        onClick = { onSongClick(song) },
                        onFavoriteClick = { onFavoriteClick(song) }
                    )
                }
            }
        }
    }
}

@Composable
fun AlbumsScreen(
    albums: List<Album>,
    onAlbumClick: (Album) -> Unit
) {
    if (albums.isEmpty()) {
        EmptyLibraryState {}
        return
    }
    LazyColumn {
        items(albums, key = { it.id }) { album ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAlbumClick(album) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtPlaceholder(size = 56.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(album.name, color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${album.artist} • ${album.songCount} songs", color = Color.Gray, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun ArtistsScreen(
    artists: List<Artist>,
    onArtistClick: (Artist) -> Unit
) {
    if (artists.isEmpty()) {
        EmptyLibraryState {}
        return
    }
    LazyColumn {
        items(artists, key = { it.name }) { artist ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onArtistClick(artist) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Person, null, tint = Color.Gray, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(artist.name, color = Color.White, fontSize = 15.sp)
                    Text("${artist.albumCount} albums • ${artist.songCount} songs", color = Color.Gray, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<Playlist>,
    onPlaylistClick: (Playlist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        Button(
            onClick = { showDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black)
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Create Playlist")
        }

        LazyColumn {
            items(playlists, key = { it.id }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlaylistClick(pl) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.QueueMusic, null, tint = Accent, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(pl.name, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                        Icon(Icons.Filled.Delete, null, tint = Color.Gray)
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("Name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        onCreatePlaylist(newName.trim())
                        newName = ""
                        showDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun FavoritesScreen(
    songs: List<Song>,
    currentSongId: Long?,
    onSongClick: (Song) -> Unit,
    onFavoriteClick: (Song) -> Unit
) {
    if (songs.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No favorites yet", color = Color.Gray)
        }
        return
    }
    LazyColumn {
        items(songs, key = { it.id }) { song ->
            SongListItem(
                song = song,
                isPlaying = song.id == currentSongId,
                isFavorite = true,
                onClick = { onSongClick(song) },
                onFavoriteClick = { onFavoriteClick(song) }
            )
        }
    }
}
