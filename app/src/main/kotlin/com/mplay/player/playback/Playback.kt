package com.mplay.player.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mplay.player.library.Song
import java.util.ArrayDeque
import java.util.concurrent.CopyOnWriteArrayList

object Playback {
    private val pending = ArrayDeque<(MediaController) -> Unit>()
    private val listeners = CopyOnWriteArrayList<(MediaController) -> Unit>()
    private var future: ListenableFuture<MediaController>? = null

    fun ensure(context: Context) {
        if (future != null) return
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val requested = MediaController.Builder(app, token).buildAsync()
        future = requested
        requested.addListener({
            val controller = runCatching { requested.get() }.getOrNull() ?: return@addListener
            controller.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    if (events.containsAny(
                            Player.EVENT_TIMELINE_CHANGED,
                            Player.EVENT_MEDIA_ITEM_TRANSITION,
                            Player.EVENT_IS_PLAYING_CHANGED,
                            Player.EVENT_PLAYBACK_STATE_CHANGED,
                            Player.EVENT_POSITION_DISCONTINUITY,
                        )
                    ) {
                        listeners.forEach { it(controller) }
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    listeners.forEach { it(controller) }
                }
            })
            val jobs = synchronized(pending) { pending.toList().also { pending.clear() } }
            jobs.forEach { it(controller) }
            listeners.forEach { it(controller) }
        }, ContextCompat.getMainExecutor(app))
    }

    fun controller(): MediaController? {
        val requested = future ?: return null
        if (!requested.isDone) return null
        return runCatching { requested.get() }.getOrNull()
    }

    fun whenReady(context: Context, block: (MediaController) -> Unit) {
        ensure(context)
        val ready = controller()
        if (ready != null) {
            block(ready)
        } else {
            synchronized(pending) { pending.add(block) }
        }
    }

    fun addOnUpdate(listener: (MediaController) -> Unit) {
        listeners.add(listener)
        controller()?.let(listener)
    }

    fun removeOnUpdate(listener: (MediaController) -> Unit) {
        listeners.remove(listener)
    }

    fun playAll(songs: List<Song>, index: Int) {
        val controller = controller() ?: return
        if (songs.isEmpty()) return
        val at = index.coerceIn(songs.indices)
        controller.setMediaItems(songs.map { it.toMediaItem() }, at, 0L)
        controller.prepare()
        controller.play()
    }
}
