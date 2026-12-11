package com.mplay.player.playlist

import android.content.Context
import com.mplay.player.library.Song
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Playlist(
    val id: String,
    val name: String,
    val songKeys: MutableList<String>,
)

object PlaylistStore {
    private const val FILE = "playlists.json"
    private val lock = Any()

    fun load(context: Context): MutableList<Playlist> = synchronized(lock) { read(context) }

    fun create(context: Context, name: String): Playlist = synchronized(lock) {
        val lists = read(context)
        val playlist = Playlist(UUID.randomUUID().toString(), name.trim().ifEmpty { "Playlist" }, mutableListOf())
        lists += playlist
        write(context, lists)
        playlist
    }

    fun rename(context: Context, id: String, name: String) = synchronized(lock) {
        val lists = read(context)
        val item = lists.find { it.id == id } ?: return
        val updated = item.copy(name = name.trim().ifEmpty { item.name })
        lists[lists.indexOf(item)] = updated
        write(context, lists)
    }

    fun delete(context: Context, id: String) = synchronized(lock) {
        val lists = read(context)
        lists.removeAll { it.id == id }
        write(context, lists)
    }

    fun addSong(context: Context, playlistId: String, song: Song): Boolean = synchronized(lock) {
        val lists = read(context)
        val item = lists.find { it.id == playlistId } ?: return false
        val key = song.storageKey()
        val legacyKey = if (song.id > 0L) "id:${song.id}" else null
        if (item.songKeys.contains(key) || (legacyKey != null && item.songKeys.contains(legacyKey))) {
            return false
        }
        item.songKeys += key
        write(context, lists)
        true
    }

    fun removeSong(context: Context, playlistId: String, song: Song) = synchronized(lock) {
        val lists = read(context)
        val item = lists.find { it.id == playlistId } ?: return
        val key = song.storageKey()
        val legacyKey = if (song.id > 0L) "id:${song.id}" else null
        item.songKeys.removeAll { it == key || (legacyKey != null && it == legacyKey) }
        write(context, lists)
    }

    fun removeKeys(context: Context, playlistId: String, keysToRemove: Set<String>): Int = synchronized(lock) {
        if (keysToRemove.isEmpty()) return 0
        val lists = read(context)
        val item = lists.find { it.id == playlistId } ?: return 0
        val before = item.songKeys.size
        item.songKeys.removeAll { it in keysToRemove }
        val removed = before - item.songKeys.size
        if (removed > 0) write(context, lists)
        removed
    }

    private fun read(context: Context): MutableList<Playlist> {
        val file = File(context.filesDir, FILE)
        if (!file.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(file.readText())
            val out = mutableListOf<Playlist>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val keys = mutableListOf<String>()
                val keyArr = obj.optJSONArray("songKeys")
                if (keyArr != null) {
                    for (j in 0 until keyArr.length()) {
                        val k = keyArr.optString(j)
                        if (k.isNotBlank()) keys += k
                    }
                } else {
                    val ids = obj.optJSONArray("songIds") ?: JSONArray()
                    for (j in 0 until ids.length()) {
                        val id = ids.optLong(j)
                        if (id != 0L) keys += "id:$id"
                    }
                }
                out += Playlist(
                    id = obj.optString("id"),
                    name = obj.optString("name", "Playlist"),
                    songKeys = keys,
                )
            }
            out
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun write(context: Context, lists: List<Playlist>) {
        val arr = JSONArray()
        for (list in lists) {
            val keys = JSONArray()
            list.songKeys.forEach { keys.put(it) }
            arr.put(
                JSONObject()
                    .put("id", list.id)
                    .put("name", list.name)
                    .put("songKeys", keys),
            )
        }
        val file = File(context.filesDir, FILE)
        val tmp = File(context.filesDir, "$FILE.tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(arr.toString())
            tmp.delete()
        }
    }
}
