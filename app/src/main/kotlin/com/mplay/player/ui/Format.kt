package com.mplay.player.ui

import com.mplay.player.R

fun formatTime(ms: Long): String {
    if (ms <= 0L || ms == Long.MAX_VALUE) return "0:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun artistOrUnknown(context: android.content.Context, artist: String?): String {
    return if (artist.isNullOrBlank()) context.getString(R.string.unknown_artist) else artist
}

fun albumOrUnknown(context: android.content.Context, album: String?): String {
    return if (album.isNullOrBlank()) context.getString(R.string.unknown_album) else album
}
