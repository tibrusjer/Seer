package com.limadd.seerr.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.ServerType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "seerr_preferences")

@JsonClass(generateAdapter = true)
internal data class ServerProfileRecord(
    val config: ServerConfig,
    val session: String? = null
)

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher = NoOpSecretCipher
) {

    constructor(context: Context) : this(context.dataStore, AndroidKeyStoreCipher)

    companion object {
        val KEY_SERVER_URL = stringPreferencesKey("server_url")
        val KEY_API_KEY = stringPreferencesKey("api_key")
        val KEY_PLEX_TOKEN = stringPreferencesKey("plex_token")
        val KEY_SERVER_TYPE = stringPreferencesKey("server_type")
        val KEY_USER_NAME = stringPreferencesKey("user_name")
        val KEY_FALLBACK_URL = stringPreferencesKey("fallback_url")
        val KEY_PROFILE_ID = stringPreferencesKey("profile_id")
        val KEY_PROFILE_NAME = stringPreferencesKey("profile_name")
        val KEY_SERVER_PROFILES = stringPreferencesKey("server_profiles")
        /** Seerr's session cookie or Ombi's access token. */
        val KEY_SESSION = stringPreferencesKey("session_cookie")
        val KEY_LAST_SEEN_REQUEST_AT = stringPreferencesKey("last_seen_request_at")
        val KEY_LAST_REQUEST_COUNT = stringPreferencesKey("last_request_count")
        val KEY_PUSHED_REQUEST_IDS = stringSetPreferencesKey("pushed_request_ids")
        val KEY_OWN_REQUEST_PROGRESS = stringSetPreferencesKey("own_request_progress")
        val KEY_PUSH_REGISTERED = booleanPreferencesKey("push_registered")
        val KEY_POSTPONED_VERSION = stringPreferencesKey("postponed_version")
        val KEY_PLEX_CLIENT_ID = stringPreferencesKey("plex_client_id")
        val KEY_RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val KEY_WIDGET_SNAPSHOT = stringPreferencesKey("widget_snapshot")

        private const val MAX_RECENT_SEARCHES = 8
        private val moshi: Moshi = Moshi.Builder().build()
        private val profilesAdapter = moshi.adapter<List<ServerProfileRecord>>(
            Types.newParameterizedType(List::class.java, ServerProfileRecord::class.java)
        )
        private val stringsAdapter = moshi.adapter<List<String>>(
            Types.newParameterizedType(List::class.java, String::class.java)
        )
        private val widgetAdapter = moshi.adapter(WidgetSnapshot::class.java)
    }

    val serverConfigFlow: Flow<ServerConfig> = dataStore.data
        .map { it.toServerConfig() }
        // Renewing the session must not look like a configuration change
        .distinctUntilChanged()

    val serverProfilesFlow: Flow<List<ServerConfig>> = dataStore.data
        .map { prefs ->
            val records = prefs.readProfiles()
            if (records.isNotEmpty()) {
                records.map { it.config }
            } else {
                listOfNotNull(prefs.toServerConfig().takeIf { it.isValid })
            }
        }
        .distinctUntilChanged()

    val recentSearchesFlow: Flow<List<String>> = dataStore.data
        .map { it.readRecentSearches() }
        .distinctUntilChanged()

    val widgetSnapshotFlow: Flow<WidgetSnapshot> = dataStore.data
        .map { it.readWidgetSnapshot() }
        .distinctUntilChanged()

    private fun Preferences.toServerConfig() = ServerConfig(
        serverUrl = this[KEY_SERVER_URL] ?: "",
        apiKey = this[KEY_API_KEY]?.let(cipher::decrypt) ?: "",
        plexToken = this[KEY_PLEX_TOKEN]?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() },
        // Only Seerr was supported before this was stored
        serverType = ServerType.entries.find { it.name == this[KEY_SERVER_TYPE] } ?: ServerType.SEERR,
        userName = this[KEY_USER_NAME],
        id = this[KEY_PROFILE_ID]?.takeIf { it.isNotBlank() } ?: ServerConfig.DEFAULT_PROFILE_ID,
        name = this[KEY_PROFILE_NAME] ?: "",
        fallbackUrl = this[KEY_FALLBACK_URL] ?: ""
    )

    private fun Preferences.readProfiles(): List<ServerProfileRecord> {
        val raw = this[KEY_SERVER_PROFILES] ?: return emptyList()
        return runCatching { profilesAdapter.fromJson(raw) }.getOrNull().orEmpty().map { record ->
            record.copy(
                config = record.config.copy(
                    apiKey = cipher.decrypt(record.config.apiKey),
                    plexToken = record.config.plexToken?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }
                ),
                session = record.session?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }
            )
        }
    }

    private fun MutablePreferences.writeProfiles(records: List<ServerProfileRecord>) {
        val encrypted = records.map { record ->
            record.copy(
                config = record.config.copy(
                    apiKey = cipher.encrypt(record.config.apiKey),
                    plexToken = record.config.plexToken?.takeIf { it.isNotBlank() }?.let(cipher::encrypt)
                ),
                session = record.session?.takeIf { it.isNotBlank() }?.let(cipher::encrypt)
            )
        }
        this[KEY_SERVER_PROFILES] = profilesAdapter.toJson(encrypted)
    }

    private fun MutablePreferences.syncActiveProfile(account: ServerConfig, session: String?) {
        val existing = readProfiles().toMutableList()
        val activeLegacy = toServerConfig().takeIf { it.isValid }
        if (existing.isEmpty() && activeLegacy != null && activeLegacy.id != account.id) {
            existing += ServerProfileRecord(
                config = activeLegacy,
                session = this[KEY_SESSION]?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }
            )
        }
        val record = ServerProfileRecord(config = account, session = session)
        val index = existing.indexOfFirst { it.config.id == account.id }
        if (index >= 0) existing[index] = record else existing += record
        writeProfiles(existing)
    }

    /** Replaces the active account. A session and alerts only make sense for the account they came from. */
    private fun MutablePreferences.setAccount(account: ServerConfig, clearSessionIfChanged: Boolean = true) {
        val previous = toServerConfig()
        val accountChanged = previous.copy(fallbackUrl = "", name = "") != account.copy(fallbackUrl = "", name = "")
        if (accountChanged) {
            if (clearSessionIfChanged) remove(KEY_SESSION)
            forgetAlerts()
        }
        this[KEY_SERVER_URL] = account.serverUrl
        this[KEY_SERVER_TYPE] = account.serverType.name
        this[KEY_PROFILE_ID] = account.id
        setOrRemove(KEY_PROFILE_NAME, account.name)
        setOrRemove(KEY_FALLBACK_URL, account.fallbackUrl)
        setSecretOrRemove(KEY_API_KEY, account.apiKey)
        setSecretOrRemove(KEY_PLEX_TOKEN, account.plexToken)
        setOrRemove(KEY_USER_NAME, account.userName)
    }

    private fun MutablePreferences.setOrRemove(key: Preferences.Key<String>, value: String?) {
        if (value.isNullOrBlank()) remove(key) else this[key] = value
    }

    private fun MutablePreferences.setSecretOrRemove(key: Preferences.Key<String>, value: String?) {
        if (value.isNullOrBlank()) remove(key) else this[key] = cipher.encrypt(value)
    }

    private fun Preferences.readRecentSearches(): List<String> {
        val raw = this[KEY_RECENT_SEARCHES] ?: return emptyList()
        return runCatching { stringsAdapter.fromJson(raw) }.getOrNull().orEmpty()
    }

    private fun Preferences.readWidgetSnapshot(): WidgetSnapshot {
        val raw = this[KEY_WIDGET_SNAPSHOT] ?: return WidgetSnapshot()
        return runCatching { widgetAdapter.fromJson(raw) }.getOrNull() ?: WidgetSnapshot()
    }

    suspend fun saveServerConfig(
        serverUrl: String,
        apiKey: String,
        plexToken: String?,
        serverType: ServerType,
        fallbackUrl: String = "",
        profileName: String = "",
        asNewProfile: Boolean = false
    ) {
        dataStore.edit { preferences ->
            val current = preferences.toServerConfig()
            val profileId = if (asNewProfile) UUID.randomUUID().toString() else current.id
            val account = ServerConfig(
                serverUrl = serverUrl.trim(),
                apiKey = apiKey.trim(),
                plexToken = plexToken?.trim() ?: if (asNewProfile) null else current.plexToken,
                serverType = serverType,
                id = profileId,
                name = profileName.trim(),
                fallbackUrl = fallbackUrl.trim()
            )
            preferences.setAccount(account)
            val session = preferences[KEY_SESSION]?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }
            preferences.syncActiveProfile(account, session)
        }
    }

    suspend fun saveFallbackUrl(fallbackUrl: String) {
        dataStore.edit { preferences ->
            val current = preferences.toServerConfig()
            if (!current.isValid) return@edit
            val updated = current.copy(fallbackUrl = fallbackUrl.trim())
            preferences.setOrRemove(KEY_FALLBACK_URL, updated.fallbackUrl)
            val session = preferences[KEY_SESSION]?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }
            preferences.syncActiveProfile(updated, session)
        }
    }

    /** Stores a completed Plex sign-in. Replaces any API key so requests run as the signed-in user. */
    suspend fun savePlexSession(serverUrl: String, plexToken: String, session: String, serverType: ServerType) {
        dataStore.edit { preferences ->
            val current = preferences.toServerConfig()
            val sameServer = current.serverUrl.trimEnd('/') == serverUrl.trim().trimEnd('/')
            val account = ServerConfig(
                serverUrl = serverUrl.trim(),
                plexToken = plexToken.trim(),
                serverType = serverType,
                id = current.id,
                name = if (sameServer) current.name else "",
                fallbackUrl = if (sameServer) current.fallbackUrl else ""
            )
            preferences.setAccount(account)
            preferences[KEY_SESSION] = cipher.encrypt(session)
            preferences.syncActiveProfile(account, session)
        }
    }

    /** Stores a sign-in with an Ombi account, without the password. */
    suspend fun savePasswordSession(serverUrl: String, userName: String, session: String) {
        dataStore.edit { preferences ->
            val current = preferences.toServerConfig()
            val sameServer = current.serverUrl.trimEnd('/') == serverUrl.trim().trimEnd('/')
            val account = ServerConfig(
                serverUrl = serverUrl.trim(),
                userName = userName.trim(),
                serverType = ServerType.OMBI,
                id = current.id,
                name = if (sameServer) current.name else "",
                fallbackUrl = if (sameServer) current.fallbackUrl else ""
            )
            preferences.setAccount(account)
            preferences[KEY_SESSION] = cipher.encrypt(session)
            preferences.syncActiveProfile(account, session)
        }
    }

    suspend fun switchProfile(profileId: String) {
        dataStore.edit { preferences ->
            val target = preferences.readProfiles().firstOrNull { it.config.id == profileId } ?: return@edit
            preferences.setAccount(target.config, clearSessionIfChanged = false)
            preferences.setSecretOrRemove(KEY_SESSION, target.session)
            preferences.forgetAlerts()
        }
    }

    suspend fun deleteProfile(profileId: String) {
        dataStore.edit { preferences ->
            val currentId = preferences.toServerConfig().id
            val remaining = preferences.readProfiles().filterNot { it.config.id == profileId }
            preferences.writeProfiles(remaining)
            if (currentId == profileId) {
                val next = remaining.firstOrNull()
                if (next != null) {
                    preferences.setAccount(next.config, clearSessionIfChanged = false)
                    preferences.setSecretOrRemove(KEY_SESSION, next.session)
                    preferences.forgetAlerts()
                } else {
                    preferences.clearActiveAccount()
                }
            }
        }
    }

    suspend fun saveSession(session: String) {
        dataStore.edit { preferences ->
            preferences[KEY_SESSION] = cipher.encrypt(session)
            val current = preferences.toServerConfig()
            if (current.isValid) preferences.syncActiveProfile(current, session)
        }
    }

    suspend fun getSessionOnce(): String? =
        dataStore.data.first()[KEY_SESSION]?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        dataStore.edit { preferences ->
            val updated = (listOf(trimmed) + preferences.readRecentSearches().filterNot {
                it.equals(trimmed, ignoreCase = true)
            }).take(MAX_RECENT_SEARCHES)
            preferences[KEY_RECENT_SEARCHES] = stringsAdapter.toJson(updated)
        }
    }

    suspend fun clearRecentSearches() {
        dataStore.edit { it.remove(KEY_RECENT_SEARCHES) }
    }

    suspend fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        dataStore.edit { preferences ->
            preferences[KEY_WIDGET_SNAPSHOT] = widgetAdapter.toJson(snapshot)
        }
    }

    suspend fun getWidgetSnapshotOnce(): WidgetSnapshot = dataStore.data.first().readWidgetSnapshot()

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

    private fun MutablePreferences.clearActiveAccount() {
        remove(KEY_SERVER_URL)
        remove(KEY_API_KEY)
        remove(KEY_PLEX_TOKEN)
        remove(KEY_SERVER_TYPE)
        remove(KEY_USER_NAME)
        remove(KEY_FALLBACK_URL)
        remove(KEY_PROFILE_ID)
        remove(KEY_PROFILE_NAME)
        remove(KEY_SESSION)
        forgetAlerts()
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
            preferences.setSecretOrRemove(KEY_PLEX_TOKEN, token.trim())
            val current = preferences.toServerConfig()
            val session = preferences[KEY_SESSION]?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }
            if (current.isValid) preferences.syncActiveProfile(current, session)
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
            val currentId = preferences.toServerConfig().id
            val remaining = preferences.readProfiles().filterNot { it.config.id == currentId }
            preferences.writeProfiles(remaining)
            val next = remaining.firstOrNull()
            if (next != null) {
                preferences.setAccount(next.config, clearSessionIfChanged = false)
                preferences.setSecretOrRemove(KEY_SESSION, next.session)
                preferences.forgetAlerts()
            } else {
                preferences.clearActiveAccount()
            }
        }
    }

    suspend fun getServerConfigOnce(): ServerConfig = serverConfigFlow.first()
}
