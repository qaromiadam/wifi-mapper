package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "wifi_mapper_settings")

data class UserSettings(
    val darkTheme: Boolean = true,
    val language: String = "en",
    val accentColor: String = "Blue",
    val userHeightMeters: Float = 1.75f
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val LANGUAGE = stringPreferencesKey("language")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val USER_HEIGHT = floatPreferencesKey("user_height_meters")
        val DEMO_SEEDED = booleanPreferencesKey("demo_seeded")
        val WELCOME_SEEN = booleanPreferencesKey("welcome_seen")
    }

    val settingsFlow: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            language = prefs[Keys.LANGUAGE] ?: "en",
            accentColor = prefs[Keys.ACCENT_COLOR] ?: "Blue",
            userHeightMeters = prefs[Keys.USER_HEIGHT] ?: 1.75f
        )
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun setLanguage(lang: String) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setAccentColor(accent: String) {
        context.settingsDataStore.edit { it[Keys.ACCENT_COLOR] = accent }
    }

    suspend fun setUserHeight(height: Float) {
        context.settingsDataStore.edit { it[Keys.USER_HEIGHT] = height.coerceIn(1.2f, 2.3f) }
    }

    suspend fun isDemoSeeded(): Boolean {
        return context.settingsDataStore.data.first()[Keys.DEMO_SEEDED] ?: false
    }

    suspend fun markDemoSeeded() {
        context.settingsDataStore.edit { it[Keys.DEMO_SEEDED] = true }
    }

    suspend fun isWelcomeSeen(): Boolean {
        return context.settingsDataStore.data.first()[Keys.WELCOME_SEEN] ?: false
    }

    suspend fun markWelcomeSeen() {
        context.settingsDataStore.edit { it[Keys.WELCOME_SEEN] = true }
    }
}
