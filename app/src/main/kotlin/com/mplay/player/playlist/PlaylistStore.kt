package com.mplay.player.playlist

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Playlist(
    val id: String,
    val name: String,
    val songIds: MutableList<Long>,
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

    fun addSong(context: Context, playlistId: String, songId: Long): Boolean = synchronized(lock) {
        val lists = read(context)
        val item = lists.find { it.id == playlistId } ?: return false
        if (item.songIds.contains(songId)) return false
        item.songIds += songId
        write(context, lists)
        true
    }

    fun removeSong(context: Context, playlistId: String, songId: Long) = synchronized(lock) {
        val lists = read(context)
        val item = lists.find { it.id == playlistId } ?: return
        item.songIds.remove(songId)
        write(context, lists)
    }

    private fun read(context: Context): MutableList<Playlist> {
        val file = File(context.filesDir, FILE)
        if (!file.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(file.readText())
            val out = mutableListOf<Playlist>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val ids = obj.optJSONArray("songIds") ?: JSONArray()
                val songIds = mutableListOf<Long>()
                for (j in 0 until ids.length()) {
                    songIds += ids.optLong(j)
                }
                out += Playlist(
                    id = obj.optString("id"),
                    name = obj.optString("name", "Playlist"),
                    songIds = songIds,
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
            val ids = JSONArray()
            list.songIds.forEach { ids.put(it) }
            arr.put(
                JSONObject()
                    .put("id", list.id)
                    .put("name", list.name)
                    .put("songIds", ids),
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
