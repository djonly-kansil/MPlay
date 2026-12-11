package com.mplay.player.ui

import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.SeekBar
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.session.MediaController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mplay.player.Io
import com.mplay.player.Prefs
import com.mplay.player.R
import com.mplay.player.databinding.ActivityLyricsBinding
import com.mplay.player.library.Song
import com.mplay.player.lyrics.Lyrics
import com.mplay.player.playback.Playback

class LyricsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLyricsBinding
    private val adapter = LyricAdapter()
    private var lyrics: Lyrics = Lyrics.missing(Lyrics.Reason.NO_FOLDER)
    private var loadedFor: String? = null
    private var loadedTreeKey: String? = null
    private var loadedGen: Long = -1L
    private var tracking = false
    private var scrimVisible = false
    private var centerTries = 0
    private var jumpNext = true

    private val hideScrim = Runnable { setScrim(false) }

    private val tick = object : Runnable {
        override fun run() {
            renderTransport()
            syncLine(animate = !jumpNext)
            jumpNext = false
            binding.list.postDelayed(this, 200L)
        }
    }

    private val onPlayback: (MediaController) -> Unit = {
        renderTitle()
        ensureLyrics()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLyricsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, binding.root).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        binding.list.itemAnimator = null
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                setScrim(!scrimVisible)
                return true
            }
        })
        binding.list.setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            false
        }
        binding.scrimTap.setOnClickListener { setScrim(false) }
        binding.backButton.setOnClickListener { finish() }
        binding.prev.setOnClickListener {
            bumpScrim()
            Playback.whenReady(this) { it.seekToPreviousMediaItem() }
        }
        binding.next.setOnClickListener {
            bumpScrim()
            Playback.whenReady(this) { it.seekToNextMediaItem() }
        }
        binding.play.setOnClickListener {
            bumpScrim()
            Playback.whenReady(this) { player ->
                if (player.isPlaying) player.pause() else player.play()
            }
        }
        binding.fontSmaller.setOnClickListener { changeFont(-2f) }
        binding.fontLarger.setOnClickListener { changeFont(2f) }
        binding.seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) = Unit
            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                tracking = true
                binding.root.removeCallbacks(hideScrim)
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                tracking = false
                val target = seekBar?.progress?.toLong() ?: return
                Playback.whenReady(this@LyricsActivity) { it.seekTo(target) }
                bumpScrim()
            }
        })
        binding.message.setOnClickListener { setScrim(!scrimVisible) }
        Playback.ensure(this)
    }

    override fun onStart() {
        super.onStart()
        if (Prefs.keepScreenOn(this)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        Playback.addOnUpdate(onPlayback)
        renderTitle()
        ensureLyrics()
        binding.list.post(tick)
    }

    override fun onStop() {
        binding.list.removeCallbacks(tick)
        binding.root.removeCallbacks(hideScrim)
        Playback.removeOnUpdate(onPlayback)
        super.onStop()
    }

    private fun renderTitle() {
        val title = Playback.controller()?.currentMediaItem?.mediaMetadata?.title
        binding.songTitle.text = title ?: getString(R.string.nothing_playing)
    }

    private fun currentDisplayName(): String? {
        return Playback.controller()
            ?.currentMediaItem
            ?.mediaMetadata
            ?.extras
            ?.getString(Song.EXTRA_DISPLAY_NAME)
    }

    private fun currentFolderKey(): String {
        return Playback.controller()
            ?.currentMediaItem
            ?.mediaMetadata
            ?.extras
            ?.getString(Song.EXTRA_FOLDER_KEY)
            .orEmpty()
    }

    private fun ensureLyrics() {
        val name = currentDisplayName()
        if (name == null) {
            showMessage(getString(R.string.nothing_playing))
            loadedFor = null
            loadedTreeKey = null
            loadedGen = -1L
            return
        }
        val treeKey = Prefs.folderTree(this)?.toString()
        val gen = com.mplay.player.lyrics.LyricsRepository.currentGeneration()
        if (name == loadedFor && treeKey == loadedTreeKey && gen == loadedGen) return
        loadedFor = name
        loadedTreeKey = treeKey
        loadedGen = gen
        val folderKey = currentFolderKey()
        showMessage(getString(R.string.lyrics_loading))
        Io.executor.execute {
            val loaded = try {
                com.mplay.player.lyrics.LyricsRepository.loadFor(this, name, folderKey)
            } catch (_: Exception) {
                Lyrics.missing(Lyrics.Reason.UNREADABLE)
            }
            runOnUiThread {
                if (isDestroyed || loadedFor != name || loadedTreeKey != treeKey || loadedGen != gen) {
                    return@runOnUiThread
                }
                lyrics = loaded
                if (loaded.kind == Lyrics.Kind.NONE) {
                    adapter.submit(emptyList(), false, Prefs.fontSp(this))
                    showMessage(messageFor(loaded.reason))
                } else {
                    binding.message.visibility = View.GONE
                    binding.list.visibility = View.VISIBLE
                    adapter.submit(loaded.lines, loaded.kind == Lyrics.Kind.LRC, Prefs.fontSp(this))
                    applyPadding(loaded.kind == Lyrics.Kind.LRC)
                    jumpNext = true
                    syncLine(animate = false)
                }
            }
        }
    }

    private fun messageFor(reason: Lyrics.Reason): String {
        return when (reason) {
            Lyrics.Reason.NO_FOLDER -> getString(R.string.lyrics_missing_folder)
            Lyrics.Reason.NO_ACCESS -> getString(R.string.lyrics_no_access)
            Lyrics.Reason.UNREADABLE -> getString(R.string.lyrics_bad)
            else -> getString(R.string.lyrics_not_found)
        }
    }

    private fun showMessage(text: String) {
        binding.list.visibility = View.GONE
        binding.message.visibility = View.VISIBLE
        binding.message.text = text
    }

    private fun applyPadding(synced: Boolean) {
        binding.list.post {
            if (synced) {
                val h = binding.list.height
                binding.list.setPadding(binding.list.paddingLeft, h / 2, binding.list.paddingRight, h / 2)
            } else {
                val pad = (24f * resources.displayMetrics.density).toInt()
                binding.list.setPadding(binding.list.paddingLeft, pad, binding.list.paddingRight, pad)
            }
            binding.list.clipToPadding = false
        }
    }

    private fun syncLine(animate: Boolean) {
        if (lyrics.kind != Lyrics.Kind.LRC) return
        val player = Playback.controller() ?: return
        val index = lyrics.activeIndex(player.currentPosition)
        val changed = adapter.setActive(index)
        if (changed || jumpNext) centerOn(index, jump = !animate)
    }

    private fun centerOn(index: Int, jump: Boolean) {
        if (index < 0) return
        val rv = binding.list
        val lm = rv.layoutManager as? LinearLayoutManager ?: return
        val child = lm.findViewByPosition(index)
        if (child == null) {
            if (centerTries++ > 5) return
            lm.scrollToPositionWithOffset(index, rv.height / 3)
            rv.post { centerOn(index, jump) }
            return
        }
        centerTries = 0
        val target = rv.height / 2 - child.height / 2
        val dy = child.top - target
        if (kotlin.math.abs(dy) < 3) return
        if (jump) rv.scrollBy(0, dy) else rv.smoothScrollBy(0, dy)
    }

    private fun renderTransport() {
        val player = Playback.controller() ?: return
        val playing = player.isPlaying
        binding.play.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        binding.play.contentDescription = getString(if (playing) R.string.pause else R.string.play)
        val duration = player.duration
        if (!tracking && duration > 0 && duration != C.TIME_UNSET) {
            binding.seek.max = duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            binding.seek.progress = player.currentPosition.coerceIn(0L, duration).toInt()
        }
    }

    private fun changeFont(delta: Float) {
        val next = (Prefs.fontSp(this) + delta).coerceIn(14f, 36f)
        Prefs.setFontSp(this, next)
        adapter.setFont(next)
        bumpScrim()
    }

    private fun setScrim(show: Boolean) {
        scrimVisible = show
        binding.scrim.visibility = if (show) View.VISIBLE else View.GONE
        binding.root.removeCallbacks(hideScrim)
        if (show) binding.root.postDelayed(hideScrim, 4000L)
    }

    private fun bumpScrim() {
        if (!scrimVisible) setScrim(true) else {
            binding.root.removeCallbacks(hideScrim)
            binding.root.postDelayed(hideScrim, 4000L)
        }
    }
}
