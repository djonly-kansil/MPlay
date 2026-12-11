package com.mplay.player.ui

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.mplay.player.Io
import com.mplay.player.R
import com.mplay.player.databinding.ActivityPlaylistDetailBinding
import com.mplay.player.library.MusicRepository
import com.mplay.player.library.Song
import com.mplay.player.playback.Playback
import com.mplay.player.playlist.PlaylistStore

class PlaylistDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPlaylistDetailBinding
    private lateinit var adapter: SongAdapter
    private var songs: List<Song> = emptyList()
    private var missingKeys: Set<String> = emptySet()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlaylistDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val id = intent.getStringExtra(EXTRA_ID)
        if (id.isNullOrBlank()) {
            finish()
            return
        }
        adapter = SongAdapter(
            onClick = { _, index ->
                val queue = songs.toList()
                Playback.whenReady(this) { Playback.playAll(queue, index) }
            },
            onLongClick = { song -> confirmRemove(id, song) },
        )
        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        binding.backButton.setOnClickListener { finish() }
        binding.playAll.setOnClickListener {
            val queue = songs.toList()
            if (queue.isEmpty()) return@setOnClickListener
            Playback.whenReady(this) { Playback.playAll(queue, 0) }
            startActivity(android.content.Intent(this, NowPlayingActivity::class.java))
        }
        binding.menuButton.setOnClickListener { showMenu(id) }
        Playback.ensure(this)
    }

    override fun onStart() {
        super.onStart()
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        reload(id)
    }

    private fun reload(id: String) {
        val playlist = PlaylistStore.load(this).find { it.id == id }
        if (playlist == null) {
            finish()
            return
        }
        binding.title.text = playlist.name
        Io.executor.execute {
            val library = try {
                MusicRepository.load(this)
            } catch (_: Exception) {
                emptyList()
            }
            val byUri = library.associateBy { it.storageKey() }
            val byLegacyId = library.filter { it.id > 0L }.associateBy { "id:${it.id}" }
            val ordered = ArrayList<Song>(playlist.songKeys.size)
            val missing = LinkedHashSet<String>()
            for (key in playlist.songKeys) {
                val found = byUri[key] ?: byLegacyId[key] ?: MusicRepository.resolveKey(this, key)
                if (found != null) {
                    ordered += found
                } else {
                    missing += key
                }
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                songs = ordered
                missingKeys = missing
                adapter.submit(ordered)
                val empty = ordered.isEmpty()
                binding.emptyText.visibility = if (empty) View.VISIBLE else View.GONE
                if (empty) {
                    binding.emptyText.setText(
                        if (missing.isNotEmpty()) R.string.song_missing else R.string.empty_playlist,
                    )
                }
                binding.list.visibility = if (empty) View.GONE else View.VISIBLE
                binding.playAll.isEnabled = !empty
                binding.playAll.alpha = if (empty) 0.4f else 1f
            }
        }
    }

    private fun confirmRemove(playlistId: String, song: Song) {
        AlertDialog.Builder(this, R.style.Theme_Mplay_Dialog)
            .setTitle(R.string.remove_song)
            .setMessage(song.title)
            .setPositiveButton(R.string.delete) { _, _ ->
                PlaylistStore.removeSong(this, playlistId, song)
                reload(playlistId)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showMenu(id: String) {
        PopupMenu(this, binding.menuButton).apply {
            menu.add(0, 1, 0, getString(R.string.rename))
            if (missingKeys.isNotEmpty()) {
                menu.add(0, 3, 1, getString(R.string.remove_missing))
            }
            menu.add(0, 2, 2, getString(R.string.delete))
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> promptRename(id)
                    2 -> confirmDelete(id)
                    3 -> {
                        PlaylistStore.removeKeys(this@PlaylistDetailActivity, id, missingKeys)
                        Toast.makeText(this@PlaylistDetailActivity, R.string.missing_removed, Toast.LENGTH_SHORT).show()
                        reload(id)
                    }
                }
                true
            }
            show()
        }
    }

    private fun promptRename(id: String) {
        val input = EditText(this).apply {
            setText(binding.title.text)
            setTextColor(0xFFF4F4F5.toInt())
            setPadding(48, 32, 48, 16)
        }
        AlertDialog.Builder(this, R.style.Theme_Mplay_Dialog)
            .setTitle(R.string.rename)
            .setView(input)
            .setPositiveButton(R.string.save) { _, _ ->
                PlaylistStore.rename(this, id, input.text?.toString().orEmpty())
                reload(id)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDelete(id: String) {
        AlertDialog.Builder(this, R.style.Theme_Mplay_Dialog)
            .setTitle(R.string.delete_playlist_title)
            .setMessage(R.string.delete_playlist_message)
            .setPositiveButton(R.string.delete) { _, _ ->
                PlaylistStore.delete(this, id)
                finish()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    companion object {
        const val EXTRA_ID = "playlist_id"
    }
}
