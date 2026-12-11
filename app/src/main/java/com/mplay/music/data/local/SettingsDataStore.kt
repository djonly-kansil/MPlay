package com.mplay.music.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mplay.music.domain.model.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LYRICS_SYNC_DEFAULT = booleanPreferencesKey("lyrics_sync_default")
        val LYRICS_FONT_SIZE = floatPreferencesKey("lyrics_font_size")
        val LYRICS_LINE_SPACING = floatPreferencesKey("lyrics_line_spacing")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SORT_ORDER = stringPreferencesKey("sort_order")
    }

    val lyricsSyncDefault: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.LYRICS_SYNC_DEFAULT] ?: true
    }

    val lyricsFontSize: Flow<Float> = context.dataStore.data.map {
        it[Keys.LYRICS_FONT_SIZE] ?: 22f
    }

    val lyricsLineSpacing: Flow<Float> = context.dataStore.data.map {
        it[Keys.LYRICS_LINE_SPACING] ?: 1.4f
    }

    val autoScroll: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.AUTO_SCROLL] ?: true
    }

    val keepScreenOn: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.KEEP_SCREEN_ON] ?: true
    }

    val sortOrder: Flow<SortOrder> = context.dataStore.data.map {
        try {
            SortOrder.valueOf(it[Keys.SORT_ORDER] ?: SortOrder.TITLE.name)
        } catch (e: Exception) {
            SortOrder.TITLE
        }
    }

    suspend fun setLyricsSyncDefault(value: Boolean) {
        context.dataStore.edit { it[Keys.LYRICS_SYNC_DEFAULT] = value }
    }

    suspend fun setLyricsFontSize(value: Float) {
        context.dataStore.edit { it[Keys.LYRICS_FONT_SIZE] = value }
    }

    suspend fun setLyricsLineSpacing(value: Float) {
        context.dataStore.edit { it[Keys.LYRICS_LINE_SPACING] = value }
    }

    suspend fun setAutoScroll(value: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SCROLL] = value }
    }

    suspend fun setKeepScreenOn(value: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = value }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.dataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }
}
