package com.mplay.player.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.mplay.player.Io
import com.mplay.player.Prefs
import com.mplay.player.R
import com.mplay.player.databinding.ActivityMainBinding
import com.mplay.player.library.ArtLoader
import com.mplay.player.library.MusicRepository
import com.mplay.player.library.Song
import com.mplay.player.playback.Playback
import com.mplay.player.playlist.PlaylistStore

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: SongAdapter
    private var allSongs: List<Song> = emptyList()
    private var shown: List<Song> = emptyList()
    private var loadMode = MusicRepository.SourceMode.DEVICE_MEDIASTORE
    private var askedPermission = false

    private val onPlayback: (androidx.media3.session.MediaController) -> Unit = { renderMini() }

    private val askPerms = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasFolderSelected() || hasAudioPermission()) {
            loadSongs()
        } else {
            showEmpty(permission = true, permanent = askedPermission && !shouldShowAudioRationale())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        adapter = SongAdapter(
            onClick = { _, index ->
                val queue = shown.toList()
                Playback.whenReady(this) {
                    if (queue.isEmpty()) return@whenReady
                    Playback.playAll(queue, index)
                }
            },
            onLongClick = { song -> pickPlaylist(song) },
        )
        binding.songList.layoutManager = LinearLayoutManager(this)
        binding.songList.adapter = adapter
        binding.songList.setHasFixedSize(true)
        binding.searchButton.setOnClickListener { toggleSearch() }
        binding.menuButton.setOnClickListener { showMenu() }
        binding.miniText.setOnClickListener { openNowPlaying() }
        binding.miniArt.setOnClickListener { openNowPlaying() }
        binding.miniPlay.setOnClickListener {
            Playback.whenReady(this) { player ->
                if (player.isPlaying) player.pause() else player.play()
            }
        }
        binding.miniNext.setOnClickListener {
            Playback.whenReady(this) { player ->
                if (player.hasNextMediaItem()) player.seekToNextMediaItem()
            }
        }
        binding.grantButton.setOnClickListener { onGrantClick() }
        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = applyFilter()
        })
        Playback.ensure(this)
        if (hasFolderSelected() || hasAudioPermission()) loadSongs() else askPerms.launch(requiredPermissions())
    }

    override fun onStart() {
        super.onStart()
        Playback.addOnUpdate(onPlayback)
        if (hasFolderSelected() || hasAudioPermission()) {
            loadSongs()
        } else {
            showEmpty(permission = true, permanent = askedPermission && !shouldShowAudioRationale())
        }
    }

    override fun onStop() {
        Playback.removeOnUpdate(onPlayback)
        super.onStop()
    }

    private fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun audioPermission(): String {
        return if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    private fun hasFolderSelected(): Boolean = Prefs.folderTree(this) != null

    private fun hasAudioPermission(): Boolean {
        return checkSelfPermission(audioPermission()) == PackageManager.PERMISSION_GRANTED
    }

    private fun shouldShowAudioRationale(): Boolean = shouldShowRequestPermissionRationale(audioPermission())

    private fun onGrantClick() {
        if (loadMode == MusicRepository.SourceMode.FOLDER_NO_ACCESS) {
            startActivity(Intent(this, SettingsActivity::class.java))
            return
        }
        if (askedPermission && !shouldShowAudioRationale()) {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
        } else {
            askedPermission = true
            askPerms.launch(requiredPermissions())
        }
    }

    private fun loadSongs() {
        Io.executor.execute {
            val result = try {
                MusicRepository.loadResult(this)
            } catch (_: Exception) {
                MusicRepository.LoadResult(emptyList(), MusicRepository.SourceMode.DEVICE_MEDIASTORE)
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                loadMode = result.mode
                allSongs = result.songs
                applyFilter()
            }
        }
    }

    private fun applyFilter() {
        if (loadMode == MusicRepository.SourceMode.FOLDER_NO_ACCESS) {
            shown = emptyList()
            adapter.submit(emptyList())
            binding.songList.visibility = View.GONE
            binding.emptyBox.visibility = View.VISIBLE
            binding.emptyText.setText(R.string.folder_lost)
            binding.grantButton.visibility = View.VISIBLE
            binding.grantButton.setText(R.string.open_settings)
            return
        }
        if (loadMode == MusicRepository.SourceMode.DEVICE_MEDIASTORE && !hasAudioPermission()) {
            showEmpty(permission = true, permanent = askedPermission && !shouldShowAudioRationale())
            return
        }
        val query = binding.searchInput.text?.toString()?.trim().orEmpty()
        shown = if (query.isEmpty()) {
            allSongs
        } else {
            allSongs.filter { song ->
                song.title.contains(query, true) ||
                    song.artist.contains(query, true) ||
                    song.album.contains(query, true)
            }
        }
        adapter.submit(shown)
        if (shown.isEmpty()) {
            binding.songList.visibility = View.GONE
            binding.emptyBox.visibility = View.VISIBLE
            binding.grantButton.visibility = View.GONE
            binding.emptyText.text = when {
                allSongs.isNotEmpty() -> getString(R.string.no_results)
                loadMode == MusicRepository.SourceMode.FOLDER_SAF -> getString(R.string.no_songs_in_folder)
                else -> getString(R.string.no_songs)
            }
        } else {
            binding.songList.visibility = View.VISIBLE
            binding.emptyBox.visibility = View.GONE
        }
    }

    private fun showEmpty(permission: Boolean, permanent: Boolean) {
        shown = emptyList()
        adapter.submit(emptyList())
        binding.songList.visibility = View.GONE
        binding.emptyBox.visibility = View.VISIBLE
        binding.emptyText.setText(R.string.permission_needed)
        binding.grantButton.visibility = if (permission) View.VISIBLE else View.GONE
        binding.grantButton.setText(if (permanent) R.string.open_settings else R.string.grant_permission)
    }

    private fun toggleSearch() {
        val show = binding.searchInput.visibility != View.VISIBLE
        binding.searchInput.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            binding.searchInput.requestFocus()
            val imm = getSystemService(InputMethodManager::class.java)
            imm.showSoftInput(binding.searchInput, InputMethodManager.SHOW_IMPLICIT)
        } else {
            binding.searchInput.setText("")
            val imm = getSystemService(InputMethodManager::class.java)
            imm.hideSoftInputFromWindow(binding.searchInput.windowToken, 0)
        }
    }

    private fun showMenu() {
        PopupMenu(this, binding.menuButton).apply {
            menu.add(0, 1, 0, getString(R.string.playlists))
            menu.add(0, 2, 1, getString(R.string.settings))
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> startActivity(Intent(this@MainActivity, PlaylistsActivity::class.java))
                    2 -> startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
                }
                true
            }
            show()
        }
    }

    private fun openNowPlaying() {
        if (Playback.controller()?.currentMediaItem == null) return
        startActivity(Intent(this, NowPlayingActivity::class.java))
    }

    private fun renderMini() {
        val player = Playback.controller()
        val item = player?.currentMediaItem
        if (player == null || item == null) {
            binding.miniBar.visibility = View.GONE
            return
        }
        binding.miniBar.visibility = View.VISIBLE
        val meta = item.mediaMetadata
        binding.miniTitle.text = meta.title ?: getString(R.string.nothing_playing)
        binding.miniArtist.text = artistOrUnknown(this, meta.artist?.toString())
        val albumId = meta.extras?.getLong(Song.EXTRA_ALBUM_ID, 0L) ?: 0L
        val contentUri = item.localConfiguration?.uri
            ?: meta.extras?.getString(Song.EXTRA_CONTENT_URI)?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val size = (48f * resources.displayMetrics.density).toInt()
        ArtLoader.load(this, contentUri, albumId, binding.miniArt, size)
        val playing = player.isPlaying
        binding.miniPlay.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        binding.miniPlay.contentDescription = getString(if (playing) R.string.pause else R.string.play)
    }

    private fun pickPlaylist(song: Song) {
        val lists = PlaylistStore.load(this)
        if (lists.isEmpty()) {
            AlertDialog.Builder(this, R.style.Theme_Mplay_Dialog)
                .setTitle(R.string.playlists)
                .setMessage(R.string.no_playlists)
                .setPositiveButton(R.string.create_playlist) { _, _ ->
                    promptName(getString(R.string.create_playlist)) { name ->
                        val created = PlaylistStore.create(this, name)
                        val added = PlaylistStore.addSong(this, created.id, song)
                        toast(if (added) R.string.added_to_playlist else R.string.already_in_playlist)
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
            return
        }
        val names = lists.map { it.name }.toTypedArray()
        AlertDialog.Builder(this, R.style.Theme_Mplay_Dialog)
            .setTitle(R.string.add_to_playlist)
            .setItems(names) { _, which ->
                val added = PlaylistStore.addSong(this, lists[which].id, song)
                toast(if (added) R.string.added_to_playlist else R.string.already_in_playlist)
            }
            .show()
    }

    private fun promptName(title: String, onSave: (String) -> Unit) {
        val input = android.widget.EditText(this).apply {
            setTextColor(0xFFF4F4F5.toInt())
            setHintTextColor(0xFF9A9AA3.toInt())
            hint = getString(R.string.playlist_name)
            setPadding(48, 32, 48, 16)
        }
        AlertDialog.Builder(this, R.style.Theme_Mplay_Dialog)
            .setTitle(title)
            .setView(input)
            .setPositiveButton(R.string.save) { _, _ -> onSave(input.text?.toString().orEmpty()) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun toast(res: Int) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show()
    }
}
