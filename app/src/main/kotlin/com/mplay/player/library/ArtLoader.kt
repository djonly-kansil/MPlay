package com.mplay.player.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import android.widget.ImageView
import com.mplay.player.Io
import com.mplay.player.R
import java.util.Collections

object ArtLoader {
    private val cache = object : LruCache<Long, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount
    }
    private val failed = Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<Long, Boolean>())

    fun load(context: Context, albumId: Long, target: ImageView, sizePx: Int) {
        target.setTag(R.id.tag_album, albumId)
        if (!target.clipToOutline) {
            target.clipToOutline = true
        }
        if (albumId <= 0L || failed.contains(albumId)) {
            target.setImageResource(R.drawable.ic_album_placeholder)
            return
        }
        cache.get(albumId)?.let {
            target.setImageBitmap(it)
            return
        }
        target.setImageResource(R.drawable.ic_album_placeholder)
        val app = context.applicationContext
        val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
        Io.executor.execute {
            val bmp = decode(app, uri, sizePx)
            if (bmp == null) {
                if (failed.size > 400) failed.clear()
                failed.add(albumId)
                return@execute
            }
            cache.put(albumId, bmp)
            target.post {
                if (target.getTag(R.id.tag_album) == albumId) {
                    target.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun decode(context: Context, uri: Uri, sizePx: Int): Bitmap? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (bytes.isEmpty() || bytes.size > 8_000_000) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample(bounds.outWidth, bounds.outHeight, sizePx)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun sample(width: Int, height: Int, req: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= req && h / 2 >= req) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}
