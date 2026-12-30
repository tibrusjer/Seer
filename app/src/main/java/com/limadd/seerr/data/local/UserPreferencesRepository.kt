package com.limadd.seerr.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.limadd.seerr.data.model.RequestProgress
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
        val KEY_SESSION_COOKIE = stringPreferencesKey("session_cookie")
        val KEY_LAST_SEEN_REQUEST_ID = intPreferencesKey("last_seen_request_id")
        val KEY_PUSHED_REQUEST_IDS = stringSetPreferencesKey("pushed_request_ids")
        val KEY_OWN_REQUEST_PROGRESS = stringSetPreferencesKey("own_request_progress")
        val KEY_PUSH_REGISTERED = booleanPreferencesKey("push_registered")
    }

    val serverConfigFlow: Flow<ServerConfig> = context.dataStore.data
        .map { preferences ->
            ServerConfig(
                serverUrl = preferences[KEY_SERVER_URL] ?: "",
                apiKey = preferences[KEY_API_KEY] ?: "",
                plexToken = preferences[KEY_PLEX_TOKEN]
            )
        }
        // Renewing the session cookie must not look like a configuration change
        .distinctUntilChanged()

    suspend fun saveServerConfig(serverUrl: String, apiKey: String, plexToken: String? = null) {
        context.dataStore.edit { preferences ->
            // Session cookies and request ids only make sense for the server they came from
            if (preferences[KEY_SERVER_URL] != serverUrl.trim()) {
                preferences.remove(KEY_SESSION_COOKIE)
                preferences.forgetAlerts()
            } else if (preferences[KEY_API_KEY].orEmpty() != apiKey.trim()) {
                preferences.forgetAlerts()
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
            if (preferences[KEY_SERVER_URL] != serverUrl.trim() || preferences[KEY_PLEX_TOKEN] != plexToken.trim()) {
                preferences.forgetAlerts()
            }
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

    /** Newest request already handled by the background check, or null before the first check. */
    suspend fun getLastSeenRequestIdOnce(): Int? = context.dataStore.data.first()[KEY_LAST_SEEN_REQUEST_ID]

    suspend fun saveLastSeenRequestId(requestId: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_SEEN_REQUEST_ID] = requestId
        }
    }

    /** What was already notified about belongs to one account on one server. */
    private fun MutablePreferences.forgetAlerts() {
        remove(KEY_LAST_SEEN_REQUEST_ID)
        remove(KEY_PUSHED_REQUEST_IDS)
        remove(KEY_OWN_REQUEST_PROGRESS)
        remove(KEY_PUSH_REGISTERED)
    }

    /** New requests a push message already told the user about, so the background check skips them. */
    suspend fun getPushedRequestIdsOnce(): Set<Int> =
        context.dataStore.data.first()[KEY_PUSHED_REQUEST_IDS].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()

    suspend fun addPushedRequestId(requestId: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PUSHED_REQUEST_IDS] = preferences[KEY_PUSHED_REQUEST_IDS].orEmpty() + "$requestId"
        }
    }

    suspend fun removePushedRequestIds(requestIds: Set<Int>) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PUSHED_REQUEST_IDS] =
                preferences[KEY_PUSHED_REQUEST_IDS].orEmpty() - requestIds.map { "$it" }.toSet()
        }
    }

    /** Last known progress of the user's own requests, or null before the first check. */
    suspend fun getOwnRequestProgressOnce(): Map<Int, String>? =
        context.dataStore.data.first()[KEY_OWN_REQUEST_PROGRESS]?.toProgressMap()

    suspend fun saveOwnRequestProgress(progress: Map<Int, String>) {
        context.dataStore.edit { preferences ->
            preferences[KEY_OWN_REQUEST_PROGRESS] = progress.map { (id, state) -> "$id:$state" }.toSet()
        }
    }

    /** Records progress the user already knows about. */
    suspend fun saveRequestProgress(requestId: Int, progress: RequestProgress) {
        context.dataStore.edit { preferences ->
            val known = preferences[KEY_OWN_REQUEST_PROGRESS]?.toProgressMap() ?: return@edit
            preferences[KEY_OWN_REQUEST_PROGRESS] =
                (known + (requestId to progress.name)).map { (id, state) -> "$id:$state" }.toSet()
        }
    }

    private fun Set<String>.toProgressMap(): Map<Int, String> = mapNotNull { entry ->
        entry.substringBefore(":").toIntOrNull()?.let { it to entry.substringAfter(":") }
    }.toMap()

    val isPushRegisteredFlow: Flow<Boolean> = context.dataStore.data
        .map { it[KEY_PUSH_REGISTERED] == true }
        .distinctUntilChanged()

    suspend fun savePushRegistered(isRegistered: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_PUSH_REGISTERED] = isRegistered
        }
    }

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

    suspend fun clearConfig() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_SERVER_URL)
            preferences.remove(KEY_API_KEY)
            preferences.remove(KEY_PLEX_TOKEN)
            preferences.remove(KEY_SESSION_COOKIE)
            preferences.forgetAlerts()
        }
    }

    suspend fun getServerConfigOnce(): ServerConfig {
        return serverConfigFlow.first()
    }
}
