package com.limadd.seerr.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.ServerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "seerr_preferences")

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.dataStore)

    companion object {
        val KEY_SERVER_URL = stringPreferencesKey("server_url")
        val KEY_API_KEY = stringPreferencesKey("api_key")
        val KEY_PLEX_TOKEN = stringPreferencesKey("plex_token")
        val KEY_SERVER_TYPE = stringPreferencesKey("server_type")
        val KEY_USER_NAME = stringPreferencesKey("user_name")
        /** Seerr's session cookie or Ombi's access token. */
        val KEY_SESSION = stringPreferencesKey("session_cookie")
        val KEY_LAST_SEEN_REQUEST_AT = stringPreferencesKey("last_seen_request_at")
        val KEY_LAST_REQUEST_COUNT = stringPreferencesKey("last_request_count")
        val KEY_PUSHED_REQUEST_IDS = stringSetPreferencesKey("pushed_request_ids")
        val KEY_OWN_REQUEST_PROGRESS = stringSetPreferencesKey("own_request_progress")
        val KEY_PUSH_REGISTERED = booleanPreferencesKey("push_registered")
        val KEY_POSTPONED_VERSION = stringPreferencesKey("postponed_version")
        val KEY_PLEX_CLIENT_ID = stringPreferencesKey("plex_client_id")
    }

    val serverConfigFlow: Flow<ServerConfig> = dataStore.data
        .map { it.toServerConfig() }
        // Renewing the session must not look like a configuration change
        .distinctUntilChanged()

    private fun Preferences.toServerConfig() = ServerConfig(
        serverUrl = this[KEY_SERVER_URL] ?: "",
        apiKey = this[KEY_API_KEY] ?: "",
        plexToken = this[KEY_PLEX_TOKEN],
        // Only Seerr was supported before this was stored
        serverType = ServerType.entries.find { it.name == this[KEY_SERVER_TYPE] } ?: ServerType.SEERR,
        userName = this[KEY_USER_NAME]
    )

    /** Replaces the account. A session and what was notified about only make sense for the one they came from. */
    private fun MutablePreferences.setAccount(account: ServerConfig) {
        if (account != toServerConfig()) {
            remove(KEY_SESSION)
            forgetAlerts()
        }
        this[KEY_SERVER_URL] = account.serverUrl
        this[KEY_SERVER_TYPE] = account.serverType.name
        setOrRemove(KEY_API_KEY, account.apiKey)
        setOrRemove(KEY_PLEX_TOKEN, account.plexToken)
        setOrRemove(KEY_USER_NAME, account.userName)
    }

    private fun MutablePreferences.setOrRemove(key: Preferences.Key<String>, value: String?) {
        if (value.isNullOrBlank()) remove(key) else this[key] = value
    }

    suspend fun saveServerConfig(serverUrl: String, apiKey: String, plexToken: String?, serverType: ServerType) {
        dataStore.edit { preferences ->
            preferences.setAccount(
                ServerConfig(
                    serverUrl = serverUrl.trim(),
                    apiKey = apiKey.trim(),
                    plexToken = plexToken?.trim() ?: preferences[KEY_PLEX_TOKEN],
                    serverType = serverType
                )
            )
        }
    }

    /**
     * Stores a completed Plex sign-in. Replaces any API key so requests run as the signed-in user.
     */
    suspend fun savePlexSession(serverUrl: String, plexToken: String, session: String, serverType: ServerType) {
        dataStore.edit { preferences ->
            preferences.setAccount(
                ServerConfig(serverUrl = serverUrl.trim(), plexToken = plexToken.trim(), serverType = serverType)
            )
            preferences[KEY_SESSION] = session
        }
    }

    /** Stores a sign-in with an Ombi account, without the password. */
    suspend fun savePasswordSession(serverUrl: String, userName: String, session: String) {
        dataStore.edit { preferences ->
            preferences.setAccount(
                ServerConfig(serverUrl = serverUrl.trim(), userName = userName.trim(), serverType = ServerType.OMBI)
            )
            preferences[KEY_SESSION] = session
        }
    }

    suspend fun saveSession(session: String) {
        dataStore.edit { preferences ->
            preferences[KEY_SESSION] = session
        }
    }

    suspend fun getSessionOnce(): String? = dataStore.data.first()[KEY_SESSION]

    /** When the newest request seen by the background check was made, or null before the first check. */
    suspend fun getLastSeenRequestAtOnce(): String? = dataStore.data.first()[KEY_LAST_SEEN_REQUEST_AT]

    suspend fun saveLastSeenRequestAt(createdAt: String) {
        dataStore.edit { preferences ->
            preferences[KEY_LAST_SEEN_REQUEST_AT] = createdAt
        }
    }

    /** The number of requests with each status at the last background check. */
    suspend fun getLastRequestCountOnce(): String? = dataStore.data.first()[KEY_LAST_REQUEST_COUNT]

    suspend fun saveLastRequestCount(count: String) {
        dataStore.edit { preferences ->
            preferences[KEY_LAST_REQUEST_COUNT] = count
        }
    }

    /** What was already notified about belongs to one account on one server. */
    private fun MutablePreferences.forgetAlerts() {
        remove(KEY_LAST_SEEN_REQUEST_AT)
        remove(KEY_LAST_REQUEST_COUNT)
        remove(KEY_PUSHED_REQUEST_IDS)
        remove(KEY_OWN_REQUEST_PROGRESS)
        remove(KEY_PUSH_REGISTERED)
    }

    /** New requests a push message already told the user about, so the background check skips them. */
    suspend fun getPushedRequestIdsOnce(): Set<Int> =
        dataStore.data.first()[KEY_PUSHED_REQUEST_IDS].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()

    suspend fun addPushedRequestId(requestId: Int) {
        dataStore.edit { preferences ->
            preferences[KEY_PUSHED_REQUEST_IDS] = preferences[KEY_PUSHED_REQUEST_IDS].orEmpty() + "$requestId"
        }
    }

    suspend fun removePushedRequestIds(requestIds: Set<Int>) {
        dataStore.edit { preferences ->
            preferences[KEY_PUSHED_REQUEST_IDS] =
                preferences[KEY_PUSHED_REQUEST_IDS].orEmpty() - requestIds.map { "$it" }.toSet()
        }
    }

    /** Last known progress of the user's own requests, or null before the first check. */
    suspend fun getOwnRequestProgressOnce(): Map<Int, String>? =
        dataStore.data.first()[KEY_OWN_REQUEST_PROGRESS]?.toProgressMap()

    suspend fun saveOwnRequestProgress(progress: Map<Int, String>) {
        dataStore.edit { preferences ->
            preferences[KEY_OWN_REQUEST_PROGRESS] = progress.map { (id, state) -> "$id:$state" }.toSet()
        }
    }

    /** Records progress the user already knows about. */
    suspend fun saveRequestProgress(requestId: Int, progress: RequestProgress) {
        dataStore.edit { preferences ->
            val known = preferences[KEY_OWN_REQUEST_PROGRESS]?.toProgressMap() ?: return@edit
            preferences[KEY_OWN_REQUEST_PROGRESS] =
                (known + (requestId to progress.name)).map { (id, state) -> "$id:$state" }.toSet()
        }
    }

    private fun Set<String>.toProgressMap(): Map<Int, String> = mapNotNull { entry ->
        entry.substringBefore(":").toIntOrNull()?.let { it to entry.substringAfter(":") }
    }.toMap()

    val isPushRegisteredFlow: Flow<Boolean> = dataStore.data
        .map { it[KEY_PUSH_REGISTERED] == true }
        .distinctUntilChanged()

    suspend fun savePushRegistered(isRegistered: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_PUSH_REGISTERED] = isRegistered
        }
    }

    /** The app update the user said "Later" to. */
    suspend fun getPostponedVersionOnce(): String? = dataStore.data.first()[KEY_POSTPONED_VERSION]

    suspend fun savePostponedVersion(version: String) {
        dataStore.edit { preferences ->
            preferences[KEY_POSTPONED_VERSION] = version
        }
    }

    /** Returns a persisted per-install UUID used to identify this device to Plex. */
    suspend fun getOrCreatePlexClientId(): String {
        val existing = dataStore.data.first()[KEY_PLEX_CLIENT_ID]
        if (!existing.isNullOrBlank()) return existing
        var resolved = ""
        dataStore.edit { preferences ->
            resolved = preferences[KEY_PLEX_CLIENT_ID]?.takeIf { it.isNotBlank() }
                ?: UUID.randomUUID().toString().also { preferences[KEY_PLEX_CLIENT_ID] = it }
        }
        return resolved
    }

    suspend fun savePlexToken(token: String) {
        dataStore.edit { preferences ->
            preferences[KEY_PLEX_TOKEN] = token.trim()
        }
    }

    suspend fun clearPlexToken() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_PLEX_TOKEN)
            preferences.remove(KEY_SESSION)
        }
    }

    suspend fun clearConfig() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_SERVER_URL)
            preferences.remove(KEY_API_KEY)
            preferences.remove(KEY_PLEX_TOKEN)
            preferences.remove(KEY_SERVER_TYPE)
            preferences.remove(KEY_USER_NAME)
            preferences.remove(KEY_SESSION)
            preferences.forgetAlerts()
        }
    }

    suspend fun getServerConfigOnce(): ServerConfig {
        return serverConfigFlow.first()
    }
}
