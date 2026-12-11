package com.mplay.music.lyrics

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.mplay.music.domain.model.Lyrics
import com.mplay.music.domain.model.LyricsLine
import com.mplay.music.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

class LyricsLoader(private val context: Context) {

    /**
     * Priority:
     * 1. Manual LRC (Storage Access Framework)
     * 2. External LRC file (same folder / same name)
     * 3. Embedded lyrics (ID3 USLT / Vorbis / etc.)
     */
    suspend fun loadLyrics(
        song: Song,
        manualLrcUri: Uri? = null
    ): Lyrics = withContext(Dispatchers.IO) {
        // 1. Manual LRC
        if (manualLrcUri != null) {
            val fromManual = readLrcFromUri(manualLrcUri)
            if (fromManual.lines.isNotEmpty()) return@withContext fromManual
        }

        // 2. External LRC by filename match
        val external = findExternalLrc(song)
        if (external != null && external.lines.isNotEmpty()) return@withContext external

        // 3. Embedded
        val embedded = loadEmbeddedLyrics(song.uri)
        if (embedded.lines.isNotEmpty()) return@withContext embedded

        Lyrics.EMPTY
    }

    private fun readLrcFromUri(uri: Uri): Lyrics {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                LrcParser.parse(text)
            } ?: Lyrics.EMPTY
        } catch (e: Exception) {
            Lyrics.EMPTY
        }
    }

    private fun findExternalLrc(song: Song): Lyrics? {
        val path = song.path ?: return null
        val base = path.substringBeforeLast('.')
        val candidates = listOf("$base.lrc", "$base.LRC")

        for (candidate in candidates) {
            try {
                val file = java.io.File(candidate)
                if (file.exists() && file.canRead()) {
                    val text = file.readText(Charsets.UTF_8)
                    val parsed = LrcParser.parse(text)
                    if (parsed.lines.isNotEmpty()) return parsed
                }
            } catch (_: Exception) {
                // ignore
            }
        }
        return null
    }

    private fun loadEmbeddedLyrics(uri: Uri): Lyrics {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            // String key "lyrics" (METADATA_KEY_LYRICS) — avoids unresolved constant on some SDKs
            val lyrics = retriever.extractMetadata("lyrics")
                ?: retriever.extractMetadata("LYRICS")

            if (!lyrics.isNullOrBlank()) {
                // Some embedded lyrics already contain LRC-style timestamps
                val parsed = LrcParser.parse(lyrics)
                if (parsed.lines.isNotEmpty() && parsed.isSynchronized) {
                    parsed
                } else {
                    // Treat as static text
                    val staticLines = lyrics.lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .map { line -> LyricsLine(0L, line) }
                    Lyrics(staticLines, isSynchronized = false)
                }
            } else {
                Lyrics.EMPTY
            }
        } catch (e: Exception) {
            Lyrics.EMPTY
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
