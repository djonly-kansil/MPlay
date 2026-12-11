package com.mplay.player.library

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.mplay.player.Prefs
import java.util.Locale

object MusicRepository {
    private const val MAX_FILES = 10_000
    private const val MAX_DEPTH = 12

    private val AUDIO_EXTS = setOf(
        "mp3", "m4a", "aac", "flac", "wav", "ogg", "oga", "opus",
        "wma", "amr", "3gp", "mid", "midi", "mka", "aiff", "aif",
        "alac", "wv", "ape",
    )

    private val MEDIASTORE_PROJECTION = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DISPLAY_NAME,
    )

    enum class SourceMode {
        DEVICE_MEDIASTORE,
        FOLDER_SAF,
        FOLDER_NO_ACCESS,
    }

    data class LoadResult(
        val songs: List<Song>,
        val mode: SourceMode,
    )

    @Volatile private var generation: Long = 0L
    @Volatile private var cachedKey: String? = null
    @Volatile private var cachedSongs: List<Song>? = null

    fun invalidate() {
        generation++
        cachedKey = null
        cachedSongs = null
    }

    fun load(context: Context): List<Song> = loadResult(context).songs

    fun loadResult(context: Context): LoadResult {
        val tree = Prefs.folderTree(context)
        if (tree != null) {
            if (!Prefs.hasFolderAccess(context, tree)) {
                return LoadResult(emptyList(), SourceMode.FOLDER_NO_ACCESS)
            }
            val key = tree.toString()
            val hit = cachedSongs
            if (hit != null && cachedKey == key) {
                return LoadResult(hit, SourceMode.FOLDER_SAF)
            }
            val startGen = generation
            val scanned = scanTree(context, tree)
            if (scanned == null) {
                return LoadResult(emptyList(), SourceMode.FOLDER_NO_ACCESS)
            }
            if (generation == startGen) {
                cachedKey = key
                cachedSongs = scanned
            }
            return LoadResult(scanned, SourceMode.FOLDER_SAF)
        }
        return LoadResult(loadMediaStore(context), SourceMode.DEVICE_MEDIASTORE)
    }

    fun resolveKey(context: Context, key: String): Song? {
        if (key.startsWith("id:")) {
            val id = key.removePrefix("id:").toLongOrNull() ?: return null
            if (id <= 0L) return null
            val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
            return querySingleMediaStore(context, uri)
        }
        val uri = runCatching { Uri.parse(key) }.getOrNull() ?: return null
        return if (uri.authority == "media") {
            querySingleMediaStore(context, uri)
        } else {
            resolveSafUri(context, uri)
        }
    }

    private fun loadMediaStore(context: Context): List<Song> {
        val songs = ArrayList<Song>(128)
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val selection =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE LOCALIZED ASC"
        try {
            context.contentResolver.query(collection, MEDIASTORE_PROJECTION, selection, null, sort)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: name.substringBeforeLast('.')
                    songs += Song(
                        id = id,
                        title = title,
                        artist = clean(cursor.getString(artistCol)),
                        album = clean(cursor.getString(albumCol)),
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        contentUri = ContentUris.withAppendedId(collection, id),
                        albumId = cursor.getLong(albumIdCol),
                        displayName = name,
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return songs
        }
        return songs
    }

    private fun querySingleMediaStore(context: Context, uri: Uri): Song? {
        return try {
            context.contentResolver.query(uri, MEDIASTORE_PROJECTION, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val id = cursor.getLong(idCol)
                val name = cursor.getString(nameCol) ?: return null
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: name.substringBeforeLast('.')
                Song(
                    id = id,
                    title = title,
                    artist = clean(cursor.getString(artistCol)),
                    album = clean(cursor.getString(albumCol)),
                    durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                    contentUri = uri,
                    albumId = cursor.getLong(albumIdCol),
                    displayName = name,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scanTree(context: Context, rootUri: Uri): List<Song>? {
        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(rootUri)
        } catch (_: Exception) {
            return null
        }
        val songs = ArrayList<Song>(128)
        val ok = walkTree(context, rootUri, rootDocId, "", 0, songs)
        if (!ok && songs.isEmpty()) return null
        songs.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        return songs
    }

    private fun walkTree(
        context: Context,
        rootUri: Uri,
        docId: String,
        folderKey: String,
        depth: Int,
        out: MutableList<Song>,
    ): Boolean {
        if (depth > MAX_DEPTH || out.size >= MAX_FILES) return true
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(rootUri, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        return try {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    if (out.size >= MAX_FILES) break
                    val childId = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: continue
                    val mime = cursor.getString(mimeCol)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val nextFolder = if (folderKey.isEmpty()) name else "$folderKey/$name"
                        walkTree(context, rootUri, childId, nextFolder, depth + 1, out)
                    } else if (isAudioFile(name, mime)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(rootUri, childId)
                        out += extractSafSong(context, docUri, name, folderKey)
                    }
                }
            } != null
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            depth > 0
        }
    }

    private fun isAudioFile(name: String, mime: String?): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext == "lrc" || ext == "txt") return false
        if (AUDIO_EXTS.contains(ext)) return true
        return mime?.startsWith("audio/") == true
    }

    private fun resolveSafUri(context: Context, uri: Uri): Song? {
        return try {
            var name: String? = null
            var mime: String? = null
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
                null,
                null,
                null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) name = c.getString(nameIdx)
                    val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    if (mimeIdx >= 0) mime = c.getString(mimeIdx)
                }
            }
            val displayName = name ?: return null
            if (!isAudioFile(displayName, mime)) return null
            extractSafSong(context, uri, displayName, "")
        } catch (_: Exception) {
            null
        }
    }

    private fun extractSafSong(
        context: Context,
        uri: Uri,
        displayName: String,
        folderKey: String,
    ): Song {
        var title = ""
        var artist = ""
        var album = ""
        var durationMs = 0L
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim().orEmpty()
            artist = clean(mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST))
            album = clean(mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM))
            durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
        } catch (_: Exception) {
            // Fall back to filename if metadata extraction fails.
        } finally {
            runCatching { mmr.release() }
        }
        val finalTitle = title.ifBlank { displayName.substringBeforeLast('.').ifBlank { displayName } }
        return Song(
            id = safId(uri.toString()),
            title = finalTitle,
            artist = artist,
            album = album,
            durationMs = durationMs,
            contentUri = uri,
            albumId = 0L,
            displayName = displayName,
            folderKey = folderKey,
        )
    }

    private fun safId(uriString: String): Long {
        var hash = -0x340d631b7bdddcdbL
        for (ch in uriString) {
            hash = hash xor ch.code.toLong()
            hash *= 0x100000001b3L
        }
        return hash or Long.MIN_VALUE
    }

    private fun clean(value: String?): String {
        val v = value?.trim().orEmpty()
        if (v.isEmpty() || v.equals("<unknown>", true) || v.equals("unknown", true)) return ""
        return v
    }
}
