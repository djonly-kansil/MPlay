package com.mplay.music.ui.lyrics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mplay.music.domain.model.Lyrics
import com.mplay.music.domain.model.RepeatMode
import com.mplay.music.domain.model.Song
import com.mplay.music.ui.components.EmptyLyricsState
import com.mplay.music.ui.components.formatDuration
import com.mplay.music.ui.theme.Accent
import kotlinx.coroutines.launch

@Composable
fun FullscreenLyricsScreen(
    song: Song?,
    lyrics: Lyrics,
    isPlaying: Boolean,
    position: Long,
    duration: Long,
    shuffle: Boolean,
    repeatMode: RepeatMode,
    fontSize: Float,
    lineSpacing: Float,
    autoScrollEnabled: Boolean,
    syncMode: Boolean,
    onSyncModeChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onPickLrc: () -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var userScrolling by remember { mutableStateOf(false) }
    var lastUserScrollTime by remember { mutableLongStateOf(0L) }

    val adjustedPosition = position + lyrics.offsetMs
    val activeIndex = remember(adjustedPosition, lyrics) {
        if (!lyrics.isSynchronized || lyrics.lines.isEmpty()) -1
        else {
            var idx = -1
            for (i in lyrics.lines.indices) {
                if (lyrics.lines[i].timeMs <= adjustedPosition) idx = i
                else break
            }
            idx
        }
    }

    // Auto scroll
    LaunchedEffect(activeIndex, autoScrollEnabled, userScrolling) {
        if (syncMode && autoScrollEnabled && activeIndex >= 0 && !userScrolling) {
            scope.launch {
                listState.animateScrollToItem(
                    index = activeIndex.coerceAtLeast(0),
                    scrollOffset = -200
                )
            }
        }
    }

    // Detect user scroll
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userScrolling = true
            lastUserScrollTime = System.currentTimeMillis()
        }
    }
    LaunchedEffect(userScrolling) {
        if (userScrolling) {
            kotlinx.coroutines.delay(3000)
            if (System.currentTimeMillis() - lastUserScrollTime >= 2800) {
                userScrolling = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Back", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    song?.displayTitle ?: "",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    song?.displayArtist ?: "",
                    color = Color.Gray,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
            IconButton(onClick = { onSyncModeChange(!syncMode) }) {
                Icon(
                    if (syncMode) Icons.Filled.Sync else Icons.Filled.Notes,
                    contentDescription = "Toggle sync",
                    tint = if (syncMode) Accent else Color.Gray
                )
            }
        }

        // Lyrics area
        Box(modifier = Modifier.weight(1f)) {
            if (lyrics.lines.isEmpty()) {
                EmptyLyricsState()
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    itemsIndexed(lyrics.lines) { index, line ->
                        val isActive = syncMode && index == activeIndex
                        val isPast = syncMode && index < activeIndex
                        Text(
                            text = line.text.ifBlank { " " },
                            color = when {
                                isActive -> Accent
                                isPast -> Color(0xFF666666)
                                else -> Color(0xFFAAAAAA)
                            },
                            fontSize = if (isActive) (fontSize + 4).sp else fontSize.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            lineHeight = (fontSize * lineSpacing).sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .clickable(enabled = syncMode && line.timeMs > 0) {
                                    onSeek(line.timeMs - lyrics.offsetMs)
                                    userScrolling = false
                                }
                        )
                    }
                }

                // Follow button when user scrolled away
                if (userScrolling && syncMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                userScrolling = false
                                scope.launch {
                                    if (activeIndex >= 0) listState.animateScrollToItem(activeIndex)
                                }
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF2A2A2A),
                                contentColor = Accent
                            )
                        ) {
                            Icon(Icons.Filled.VerticalAlignCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Follow")
                        }
                    }
                }
            }
        }

        // Bottom player controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0A0A))
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            val progress = if (duration > 0) position.toFloat() / duration else 0f
            Slider(
                value = progress.coerceIn(0f, 1f),
                onValueChange = { onSeek((it * duration).toLong()) },
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = Accent,
                    activeTrackColor = Accent,
                    inactiveTrackColor = Color.DarkGray
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatDuration(position), color = Color.Gray, fontSize = 11.sp)
                Text(formatDuration(duration), color = Color.Gray, fontSize = 11.sp)
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onShuffle) {
                    Icon(Icons.Filled.Shuffle, null, tint = if (shuffle) Accent else Color.Gray, modifier = Modifier.size(22.dp))
                }
                IconButton(onClick = onPrevious) {
                    Icon(Icons.Filled.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Accent)
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        null,
                        tint = Color.Black,
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Filled.SkipNext, null, tint = Color.White, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = onRepeat) {
                    Icon(
                        if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        null,
                        tint = if (repeatMode != RepeatMode.OFF) Accent else Color.Gray,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            // LRC pick
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(onClick = onPickLrc) {
                    Text("Load LRC", color = Color.Gray, fontSize = 12.sp)
                }
            }
        }
    }
}
