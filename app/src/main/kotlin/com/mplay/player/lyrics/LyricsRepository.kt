package com.mplay.player.lyrics

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.mplay.player.Prefs
import java.util.Locale

object LyricsRepository {
    private const val MAX_FILES = 10_000
    private const val MAX_DEPTH = 12
    private const val MAX_BYTES = 1_048_576

    @Volatile private var generation: Long = 0L
    @Volatile private var cachedKey: String? = null
    @Volatile private var cached: Map<String, List<LyricFile>>? = null

    data class LyricFile(
        val uri: Uri,
        val ext: String,
        val folderKey: String = "",
    )

    fun invalidate() {
        generation++
        cached = null
        cachedKey = null
    }

    fun currentGeneration(): Long = generation

    fun index(context: Context): Map<String, List<LyricFile>> {
        val uri = Prefs.folderTree(context)
        val key = uri?.toString()
        val hit = cached
        if (hit != null && cachedKey == key) return hit
        val startGen = generation
        val loaded = if (uri == null) emptyMap() else scan(context, uri)
        if (generation == startGen) {
            cachedKey = key
            cached = loaded
        }
        return loaded
    }

    fun loadFor(context: Context, displayName: String, folderKey: String = ""): Lyrics {
        val tree = Prefs.folderTree(context)
            ?: return Lyrics.missing(Lyrics.Reason.NO_FOLDER)
        if (!hasAccess(context, tree)) return Lyrics.missing(Lyrics.Reason.NO_ACCESS)
        return try {
            val base = displayName.substringBeforeLast('.').trim().lowercase(Locale.ROOT)
            if (base.isEmpty()) return Lyrics.missing(Lyrics.Reason.NOT_FOUND)
            val candidates = index(context)[base].orEmpty()
            val file = pickBest(candidates, folderKey)
                ?: return Lyrics.missing(Lyrics.Reason.NOT_FOUND)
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

    fun hasAccess(context: Context, uri: Uri): Boolean = Prefs.hasFolderAccess(context, uri)

    private fun pickBest(candidates: List<LyricFile>, folderKey: String): LyricFile? {
        if (candidates.isEmpty()) return null
        if (folderKey.isNotEmpty()) {
            candidates.firstOrNull { it.folderKey == folderKey && it.ext == "lrc" }?.let { return it }
            candidates.firstOrNull { it.folderKey == folderKey && it.ext == "txt" }?.let { return it }
        }
        return candidates.firstOrNull { it.ext == "lrc" } ?: candidates.firstOrNull()
    }

    private fun scan(context: Context, rootUri: Uri): Map<String, List<LyricFile>> {
        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(rootUri)
        } catch (_: Exception) {
            return emptyMap()
        }
        val map = HashMap<String, MutableList<LyricFile>>()
        val count = intArrayOf(0)
        walk(context, rootUri, rootDocId, "", 0, map, count)
        return map
    }

    private fun walk(
        context: Context,
        rootUri: Uri,
        docId: String,
        folderKey: String,
        depth: Int,
        map: MutableMap<String, MutableList<LyricFile>>,
        count: IntArray,
    ) {
        if (depth > MAX_DEPTH || count[0] >= MAX_FILES) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(rootUri, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        try {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    if (count[0] >= MAX_FILES) return
                    val childId = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: continue
                    val mime = cursor.getString(mimeCol)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        val nextFolder = if (folderKey.isEmpty()) name else "$folderKey/$name"
                        walk(context, rootUri, childId, nextFolder, depth + 1, map, count)
                    } else {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(rootUri, childId)
                        if (addFile(name, docUri, folderKey, map)) {
                            count[0]++
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Skip unreadable subtree.
        }
    }

    private fun addFile(
        name: String,
        uri: Uri,
        folderKey: String,
        map: MutableMap<String, MutableList<LyricFile>>,
    ): Boolean {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return false
        val ext = name.substring(dot + 1).lowercase(Locale.ROOT)
        if (ext != "lrc" && ext != "txt") return false
        val base = name.substring(0, dot).trim().lowercase(Locale.ROOT)
        if (base.isEmpty()) return false
        map.getOrPut(base) { ArrayList(2) }.add(LyricFile(uri, ext, folderKey))
        return true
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
