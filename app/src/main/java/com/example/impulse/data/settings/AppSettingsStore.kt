package com.example.impulse.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.impulse.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.impulsePreferences by preferencesDataStore(name = "impulse_settings")

class AppSettingsStore(context: Context) {
    private val dataStore = context.applicationContext.impulsePreferences
    val backendBaseUrl: Flow<String> = dataStore.data.map { preferences ->
        preferences[BACKEND_URL] ?: BuildConfig.API_BASE_URL
    }
    val currentUserId: Flow<Long?> = dataStore.data.map { it[CURRENT_USER_ID] }

    suspend fun setBackendBaseUrl(value: String) {
        dataStore.edit { preferences -> preferences[BACKEND_URL] = value.trim().let { if (it.endsWith('/')) it else "$it/" } }
    }

    suspend fun setCurrentUserId(id: Long?) {
        dataStore.edit { preferences ->
            if (id == null) preferences.remove(CURRENT_USER_ID) else preferences[CURRENT_USER_ID] = id
        }
    }

    companion object {
        private val BACKEND_URL = stringPreferencesKey("backend_base_url")
        private val CURRENT_USER_ID = longPreferencesKey("current_user_id")
    }
}
