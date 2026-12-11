package com.mplay.player.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.util.Size
import android.widget.ImageView
import com.mplay.player.Io
import com.mplay.player.R
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

object ArtLoader {
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val failed = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    fun clearCache() {
        cache.evictAll()
        failed.clear()
    }

    fun load(
        context: Context,
        contentUri: Uri?,
        albumId: Long,
        target: ImageView,
        sizePx: Int,
    ) {
        val cacheKey = contentUri?.toString() ?: if (albumId > 0L) "album:$albumId" else null
        target.setTag(R.id.tag_album, cacheKey)
        if (!target.clipToOutline) {
            target.clipToOutline = true
        }
        if (cacheKey == null || failed.contains(cacheKey)) {
            target.setImageResource(R.drawable.ic_album_placeholder)
            return
        }
        cache.get(cacheKey)?.let {
            target.setImageBitmap(it)
            return
        }
        target.setImageResource(R.drawable.ic_album_placeholder)
        val app = context.applicationContext
        val req = sizePx.coerceAtLeast(128)
        Io.executor.execute {
            val bmp = loadBitmap(app, contentUri, albumId, req)
            if (bmp == null) {
                if (failed.size > 600) failed.clear()
                failed.add(cacheKey)
                return@execute
            }
            cache.put(cacheKey, bmp)
            target.post {
                if (target.getTag(R.id.tag_album) == cacheKey) {
                    target.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun loadBitmap(
        context: Context,
        contentUri: Uri?,
        albumId: Long,
        reqSize: Int,
    ): Bitmap? {
        if (contentUri != null) {
            if (contentUri.authority == "media") {
                try {
                    val thumb = context.contentResolver.loadThumbnail(
                        contentUri,
                        Size(reqSize, reqSize),
                        null,
                    )
                    if (thumb != null) return thumb
                } catch (_: Exception) {
                    // Fall through to embedded picture / legacy album art.
                }
            }
            decodeEmbedded(context, contentUri, reqSize)?.let { return it }
        }
        if (albumId > 0L) {
            val albumUri = Uri.parse("content://media/external/audio/albumart/$albumId")
            decodeStream(context, albumUri, reqSize)?.let { return it }
        }
        return null
    }

    private fun decodeEmbedded(context: Context, uri: Uri, sizePx: Int): Bitmap? {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            val bytes = mmr.embeddedPicture ?: return null
            decodeBytes(bytes, sizePx)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun decodeStream(context: Context, uri: Uri, sizePx: Int): Bitmap? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            decodeBytes(bytes, sizePx)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeBytes(bytes: ByteArray, sizePx: Int): Bitmap? {
        if (bytes.isEmpty() || bytes.size > 8_000_000) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample(bounds.outWidth, bounds.outHeight, sizePx)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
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
