package com.mplay.player.lyrics

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.util.Locale

object LyricsRepository {
    private const val MAX_FILES = 10_000
    private const val MAX_DEPTH = 12
    private const val MAX_BYTES = 1_048_576

    @Volatile private var cachedKey: String? = null
    @Volatile private var cached: Map<String, LyricFile>? = null

    data class LyricFile(val uri: Uri, val ext: String)

    fun invalidate() {
        cached = null
        cachedKey = null
    }

    fun index(context: Context): Map<String, LyricFile> {
        val uri = com.mplay.player.Prefs.lyricsTree(context)
        val key = uri?.toString()
        val hit = cached
        if (hit != null && cachedKey == key) return hit
        val loaded = if (uri == null) emptyMap() else scan(context, uri)
        cachedKey = key
        cached = loaded
        return loaded
    }

    fun loadFor(context: Context, displayName: String): Lyrics {
        val tree = com.mplay.player.Prefs.lyricsTree(context)
            ?: return Lyrics.missing(Lyrics.Reason.NO_FOLDER)
        if (!hasAccess(context, tree)) return Lyrics.missing(Lyrics.Reason.NO_ACCESS)
        return try {
            val base = displayName.substringBeforeLast('.').trim().lowercase(Locale.ROOT)
            if (base.isEmpty()) return Lyrics.missing(Lyrics.Reason.NOT_FOUND)
            val file = index(context)[base] ?: return Lyrics.missing(Lyrics.Reason.NOT_FOUND)
            val bytes = context.contentResolver.openInputStream(file.uri)?.use { it.readBytes() }
                ?: return Lyrics.missing(Lyrics.Reason.UNREADABLE)
            if (bytes.isEmpty() || bytes.size > MAX_BYTES) return Lyrics.missing(Lyrics.Reason.UNREADABLE)
            val text = decode(bytes)
            if (text.isBlank()) return Lyrics.missing(Lyrics.Reason.UNREADABLE)
            if (file.ext == "lrc") LrcParser.parse(text) else LrcParser.plain(text)
        } catch (_: SecurityException) {
            invalidate()
            Lyrics.missing(Lyrics.Reason.NO_ACCESS)
        } catch (_: Exception) {
            Lyrics.missing(Lyrics.Reason.UNREADABLE)
        }
    }

    fun hasAccess(context: Context, uri: Uri): Boolean {
        return context.contentResolver.persistedUriPermissions.any { perm ->
            perm.isReadPermission && perm.uri == uri
        }
    }

    private fun scan(context: Context, rootUri: Uri): Map<String, LyricFile> {
        val root = DocumentFile.fromTreeUri(context, rootUri) ?: return emptyMap()
        val map = HashMap<String, LyricFile>()
        walk(root, map, 0)
        return map
    }

    private fun walk(dir: DocumentFile, map: MutableMap<String, LyricFile>, depth: Int) {
        if (depth > MAX_DEPTH || map.size >= MAX_FILES) return
        val children = try {
            dir.listFiles()
        } catch (_: Exception) {
            return
        }
        for (child in children) {
            if (map.size >= MAX_FILES) return
            if (child.isDirectory) {
                walk(child, map, depth + 1)
            } else {
                addFile(child, map)
            }
        }
    }

    private fun addFile(file: DocumentFile, map: MutableMap<String, LyricFile>) {
        val name = file.name ?: return
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return
        val ext = name.substring(dot + 1).lowercase(Locale.ROOT)
        if (ext != "lrc" && ext != "txt") return
        val base = name.substring(0, dot).trim().lowercase(Locale.ROOT)
        if (base.isEmpty()) return
        val existing = map[base]
        if (existing == null || (ext == "lrc" && existing.ext != "lrc")) {
            map[base] = LyricFile(file.uri, ext)
        }
    }

    private fun decode(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        return String(bytes, Charsets.UTF_8)
    }
}
