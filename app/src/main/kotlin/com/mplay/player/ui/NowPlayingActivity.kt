package com.mplay.player.ui

import android.content.Intent
import android.graphics.Outline
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.mplay.player.Prefs
import com.mplay.player.R
import com.mplay.player.databinding.ActivityNowPlayingBinding
import com.mplay.player.library.ArtLoader
import com.mplay.player.library.Song
import com.mplay.player.playback.Playback

class NowPlayingActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNowPlayingBinding
    private var tracking = false
    private var lastErrorAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            renderProgress()
            binding.seek.postDelayed(this, 250L)
        }
    }

    private val onPlayback: (MediaController) -> Unit = { player ->
        render(player)
        if (player.playerError != null && System.currentTimeMillis() - lastErrorAt > 2500L) {
            lastErrorAt = System.currentTimeMillis()
            Toast.makeText(this, R.string.playback_error, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNowPlayingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.art.clipToOutline = true
        binding.art.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val radius = 20f * resources.displayMetrics.density
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        binding.backButton.setOnClickListener { finish() }
        binding.lyricsButton.setOnClickListener {
            startActivity(Intent(this, LyricsActivity::class.java))
        }
        binding.prev.setOnClickListener { Playback.whenReady(this) { it.seekToPreviousMediaItem() } }
        binding.next.setOnClickListener { Playback.whenReady(this) { it.seekToNextMediaItem() } }
        binding.play.setOnClickListener {
            Playback.whenReady(this) { player ->
                if (player.isPlaying) player.pause() else player.play()
            }
        }
        binding.seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) binding.position.text = formatTime(progress.toLong())
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                tracking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                tracking = false
                val target = seekBar?.progress?.toLong() ?: return
                Playback.whenReady(this@NowPlayingActivity) { it.seekTo(target) }
            }
        })
        Playback.ensure(this)
    }

    override fun onStart() {
        super.onStart()
        if (Prefs.keepScreenOn(this)) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        Playback.addOnUpdate(onPlayback)
        binding.seek.post(tick)
    }

    override fun onStop() {
        binding.seek.removeCallbacks(tick)
        Playback.removeOnUpdate(onPlayback)
        super.onStop()
    }

    private fun render(player: MediaController) {
        val item = player.currentMediaItem
        if (item == null) {
            binding.songTitle.setText(R.string.nothing_playing)
            binding.artist.text = ""
            binding.album.text = ""
            return
        }
        val meta = item.mediaMetadata
        binding.songTitle.text = meta.title ?: getString(R.string.nothing_playing)
        binding.artist.text = artistOrUnknown(this, meta.artist?.toString())
        binding.album.text = albumOrUnknown(this, meta.albumTitle?.toString())
        val albumId = meta.extras?.getLong(Song.EXTRA_ALBUM_ID, 0L) ?: 0L
        val contentUri = item.localConfiguration?.uri
            ?: meta.extras?.getString(Song.EXTRA_CONTENT_URI)?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val size = resources.displayMetrics.widthPixels
        ArtLoader.load(this, contentUri, albumId, binding.art, size)
        val playing = player.isPlaying
        binding.play.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        binding.play.contentDescription = getString(if (playing) R.string.pause else R.string.play)
        renderProgress()
    }

    private fun renderProgress() {
        val player = Playback.controller() ?: return
        val duration = player.duration
        val known = duration > 0 && duration != C.TIME_UNSET
        if (known) {
            val max = duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            if (binding.seek.max != max) binding.seek.max = max
            binding.duration.text = formatTime(duration)
            if (!tracking) {
                val pos = player.currentPosition.coerceIn(0L, duration)
                binding.seek.progress = pos.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                binding.position.text = formatTime(pos)
            }
        } else {
            binding.duration.text = formatTime(0)
            if (!tracking) binding.position.text = formatTime(player.currentPosition)
        }
        binding.prev.isEnabled = player.currentMediaItemIndex > 0 || player.repeatMode != Player.REPEAT_MODE_OFF
        binding.next.isEnabled = player.hasNextMediaItem()
    }
}
