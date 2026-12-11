package com.mplay.player

import android.content.Context
import android.net.Uri

object Prefs {
    private const val FILE = "mplay_prefs"
    private const val TREE = "lyrics_tree"
    private const val FONT = "font_sp"
    private const val KEEP = "keep_screen"

    private fun sp(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun folderTree(context: Context): Uri? {
        val raw = sp(context).getString(TREE, null) ?: return null
        return runCatching { Uri.parse(raw) }.getOrNull()
    }

    fun setFolderTree(context: Context, uri: Uri) {
        sp(context).edit().putString(TREE, uri.toString()).apply()
    }

    fun clearFolderTree(context: Context) {
        sp(context).edit().remove(TREE).apply()
    }

    fun hasFolderAccess(context: Context, uri: Uri): Boolean {
        return context.contentResolver.persistedUriPermissions.any { perm ->
            perm.isReadPermission && perm.uri == uri
        }
    }

    fun lyricsTree(context: Context): Uri? = folderTree(context)

    fun setLyricsTree(context: Context, uri: Uri) = setFolderTree(context, uri)

    fun clearLyricsTree(context: Context) = clearFolderTree(context)

    fun fontSp(context: Context): Float = sp(context).getFloat(FONT, 18f)

    fun setFontSp(context: Context, value: Float) {
        sp(context).edit().putFloat(FONT, value.coerceIn(14f, 36f)).apply()
    }

    fun keepScreenOn(context: Context): Boolean = sp(context).getBoolean(KEEP, false)

    fun setKeepScreenOn(context: Context, value: Boolean) {
        sp(context).edit().putBoolean(KEEP, value).apply()
    }
}
