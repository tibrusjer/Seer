package com.limadd.seerr.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "seerr_preferences")

class UserPreferencesRepository(private val context: Context) {

    companion object {
        val KEY_SERVER_URL = stringPreferencesKey("server_url")
        val KEY_API_KEY = stringPreferencesKey("api_key")
        val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token")
    }

    val serverConfigFlow: Flow<ServerConfig> = context.dataStore.data
        .map { preferences ->
            ServerConfig(
                serverUrl = preferences[KEY_SERVER_URL] ?: "",
                apiKey = preferences[KEY_API_KEY] ?: "",
                fcmToken = preferences[KEY_FCM_TOKEN]
            )
        }

    suspend fun saveServerConfig(serverUrl: String, apiKey: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SERVER_URL] = serverUrl.trim()
            preferences[KEY_API_KEY] = apiKey.trim()
        }
    }

    suspend fun saveFcmToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FCM_TOKEN] = token
        }
    }

    suspend fun clearConfig() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_SERVER_URL)
            preferences.remove(KEY_API_KEY)
            preferences.remove(KEY_FCM_TOKEN)
        }
    }

    suspend fun getServerConfigOnce(): ServerConfig {
        return serverConfigFlow.first()
    }
}
