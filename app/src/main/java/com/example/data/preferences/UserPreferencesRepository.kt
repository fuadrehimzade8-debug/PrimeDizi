package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.ui.theme.NightModeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.primeDataStore: DataStore<Preferences> by preferencesDataStore(name = "primedizi_prefs")

data class UserSettings(
    val language: AppLanguage = AppLanguage.TR,
    val nightMode: NightModeStyle = NightModeStyle.NAVY_CINEMA,
    val preferredQuality: String = "1080p",
    val subtitlesEnabled: Boolean = true,
    val adminUploadEndpoint: String = ""
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val NIGHT_MODE = stringPreferencesKey("night_mode")
        val QUALITY = stringPreferencesKey("preferred_quality")
        val SUBTITLES = booleanPreferencesKey("subtitles_enabled")
        val UPLOAD_ENDPOINT = stringPreferencesKey("admin_upload_endpoint")
    }

    val settingsFlow: Flow<UserSettings> = context.primeDataStore.data.map { prefs ->
        UserSettings(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            nightMode = NightModeStyle.fromKey(prefs[Keys.NIGHT_MODE]),
            preferredQuality = prefs[Keys.QUALITY] ?: "1080p",
            subtitlesEnabled = prefs[Keys.SUBTITLES] ?: true,
            adminUploadEndpoint = prefs[Keys.UPLOAD_ENDPOINT] ?: ""
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.primeDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setNightMode(mode: NightModeStyle) {
        context.primeDataStore.edit { it[Keys.NIGHT_MODE] = mode.key }
    }

    suspend fun setPreferredQuality(quality: String) {
        context.primeDataStore.edit { it[Keys.QUALITY] = quality }
    }

    suspend fun setSubtitlesEnabled(enabled: Boolean) {
        context.primeDataStore.edit { it[Keys.SUBTITLES] = enabled }
    }

    suspend fun setAdminUploadEndpoint(endpoint: String) {
        context.primeDataStore.edit { it[Keys.UPLOAD_ENDPOINT] = endpoint.trim() }
    }
}
