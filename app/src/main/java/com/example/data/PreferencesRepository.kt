package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LanguageMode
import com.example.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.shanviDataStore: DataStore<Preferences> by preferencesDataStore(name = "shanvi_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val CONFIRM_SYSTEM_ACTIONS = booleanPreferencesKey("confirm_system_actions")
    }

    val preferences: Flow<UserPreferences> = context.shanviDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            UserPreferences(
                languageMode = LanguageMode.fromCode(prefs[Keys.LANGUAGE_MODE]),
                autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true,
                speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.75f, 1.5f),
                confirmSystemActions = prefs[Keys.CONFIRM_SYSTEM_ACTIONS] ?: false
            )
        }

    suspend fun setLanguageMode(mode: LanguageMode) {
        context.shanviDataStore.edit { it[Keys.LANGUAGE_MODE] = mode.code }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.shanviDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.shanviDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.75f, 1.5f) }
    }

    suspend fun setConfirmSystemActions(enabled: Boolean) {
        context.shanviDataStore.edit { it[Keys.CONFIRM_SYSTEM_ACTIONS] = enabled }
    }
}
