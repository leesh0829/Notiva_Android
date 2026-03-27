package com.novita.android.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.novita.android.feature.settings.AiProvider
import com.novita.android.feature.settings.AiSettings
import com.novita.android.feature.settings.DEFAULT_SUMMARY_MODEL
import com.novita.android.feature.settings.DEFAULT_TRANSCRIPTION_MODEL
import com.novita.android.feature.settings.WEB_ALIGNED_SUMMARY_STYLE
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "novita_settings")

class AppSettingsRepository(
    private val context: Context,
) {
    private val apiKey = stringPreferencesKey("openai_api_key")

    val settings: Flow<AiSettings> = context.dataStore.data.map { preferences ->
        AiSettings(
            openAiApiKey = preferences[apiKey].orEmpty(),
            aiProvider = AiProvider.OPENAI_CLOUD,
            transcriptionModel = DEFAULT_TRANSCRIPTION_MODEL,
            summaryModel = DEFAULT_SUMMARY_MODEL,
            summaryStyle = WEB_ALIGNED_SUMMARY_STYLE.trim(),
            autoSummarize = true,
        )
    }

    suspend fun update(next: AiSettings) {
        context.dataStore.edit { preferences ->
            preferences[apiKey] = next.openAiApiKey.trim()
        }
    }

    suspend fun clearApiKey() {
        context.dataStore.edit { preferences ->
            preferences.remove(apiKey)
        }
    }
}
