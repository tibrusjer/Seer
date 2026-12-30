package com.limadd.seerr.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "seerr_preferences")

class UserPreferencesRepository(private val context: Context) {

    companion object {
        val KEY_SERVER_URL = stringPreferencesKey("server_url")
        val KEY_API_KEY = stringPreferencesKey("api_key")
        val KEY_PLEX_TOKEN = stringPreferencesKey("plex_token")
        val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token")
        val KEY_SESSION_COOKIE = stringPreferencesKey("session_cookie")
    }

    val serverConfigFlow: Flow<ServerConfig> = context.dataStore.data
        .map { preferences ->
            ServerConfig(
                serverUrl = preferences[KEY_SERVER_URL] ?: "",
                apiKey = preferences[KEY_API_KEY] ?: "",
                plexToken = preferences[KEY_PLEX_TOKEN],
                fcmToken = preferences[KEY_FCM_TOKEN]
            )
        }
        // Renewing the session cookie must not look like a configuration change
        .distinctUntilChanged()

    suspend fun saveServerConfig(serverUrl: String, apiKey: String, plexToken: String? = null) {
        context.dataStore.edit { preferences ->
            // A session cookie is only valid for the server that issued it
            if (preferences[KEY_SERVER_URL] != serverUrl.trim()) {
                preferences.remove(KEY_SESSION_COOKIE)
            }
            preferences[KEY_SERVER_URL] = serverUrl.trim()
            preferences[KEY_API_KEY] = apiKey.trim()
            if (plexToken != null) {
                preferences[KEY_PLEX_TOKEN] = plexToken.trim()
            }
        }
    }

    /**
     * Stores a completed Plex sign-in. Replaces any API key so requests run as the signed-in user.
     */
    suspend fun savePlexSession(serverUrl: String, plexToken: String, sessionCookie: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SERVER_URL] = serverUrl.trim()
            preferences[KEY_PLEX_TOKEN] = plexToken.trim()
            preferences[KEY_SESSION_COOKIE] = sessionCookie
            preferences.remove(KEY_API_KEY)
        }
    }

    suspend fun saveSessionCookie(sessionCookie: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SESSION_COOKIE] = sessionCookie
        }
    }

    suspend fun getSessionCookieOnce(): String? = context.dataStore.data.first()[KEY_SESSION_COOKIE]

    suspend fun savePlexToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PLEX_TOKEN] = token.trim()
        }
    }

    suspend fun clearPlexToken() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_PLEX_TOKEN)
            preferences.remove(KEY_SESSION_COOKIE)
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
            preferences.remove(KEY_PLEX_TOKEN)
            preferences.remove(KEY_FCM_TOKEN)
            preferences.remove(KEY_SESSION_COOKIE)
        }
    }

    suspend fun getServerConfigOnce(): ServerConfig {
        return serverConfigFlow.first()
    }
}
