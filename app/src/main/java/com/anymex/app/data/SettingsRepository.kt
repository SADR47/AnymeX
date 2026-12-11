package com.anymex.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { Light, Dark }
enum class MediaType { Anime, Manga }

/** When to download covers and title info for your whole list ahead of time. */
enum class DownloadAhead(val label: String) { WifiOnly("Wi-Fi only"), Always("Always"), Off("Off") }

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val defaultTabKey = stringPreferencesKey("default_tab")
    private val hapticsKey = androidx.datastore.preferences.core.booleanPreferencesKey("haptics")
    private val aheadKey = stringPreferencesKey("download_ahead")
    private fun recentKey(type: MediaType) = stringPreferencesKey("recent_${type.name}")

    val theme: Flow<ThemeMode> = context.dataStore.data.map { p ->
        p[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.Dark
    }

    val defaultTab: Flow<MediaType> = context.dataStore.data.map { p ->
        p[defaultTabKey]?.let { runCatching { MediaType.valueOf(it) }.getOrNull() } ?: MediaType.Anime
    }

    /** Little vibrations on taps and changes; on unless switched off. */
    val haptics: Flow<Boolean> = context.dataStore.data.map { p -> p[hapticsKey] ?: true }

    suspend fun setHaptics(on: Boolean) {
        context.dataStore.edit { it[hapticsKey] = on }
    }

    val downloadAhead: Flow<DownloadAhead> = context.dataStore.data.map { p ->
        p[aheadKey]?.let { runCatching { DownloadAhead.valueOf(it) }.getOrNull() } ?: DownloadAhead.WifiOnly
    }

    suspend fun setDownloadAhead(v: DownloadAhead) {
        context.dataStore.edit { it[aheadKey] = v.name }
    }

    fun recentSearches(type: MediaType): Flow<List<String>> = context.dataStore.data.map { p ->
        p[recentKey(type)]?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
    }

    suspend fun addRecentSearch(type: MediaType, query: String) {
        val q = query.trim().take(64)
        if (q.length < 2) return
        context.dataStore.edit { p ->
            val old = p[recentKey(type)]?.split('\n').orEmpty()
            p[recentKey(type)] = (listOf(q) + old.filter { !it.equals(q, ignoreCase = true) && it.isNotBlank() })
                .take(8).joinToString("\n")
        }
    }

    suspend fun clearRecentSearches(type: MediaType) {
        context.dataStore.edit { it.remove(recentKey(type)) }
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setDefaultTab(type: MediaType) {
        context.dataStore.edit { it[defaultTabKey] = type.name }
    }
}
