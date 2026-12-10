package com.anymex.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { System, Light, Dark, Amoled }
enum class MediaType { Anime, Manga }

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val defaultTabKey = stringPreferencesKey("default_tab")

    val theme: Flow<ThemeMode> = context.dataStore.data.map { p ->
        p[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.System
    }

    val defaultTab: Flow<MediaType> = context.dataStore.data.map { p ->
        p[defaultTabKey]?.let { runCatching { MediaType.valueOf(it) }.getOrNull() } ?: MediaType.Anime
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setDefaultTab(type: MediaType) {
        context.dataStore.edit { it[defaultTabKey] = type.name }
    }
}
