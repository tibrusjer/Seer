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
import com.limadd.seerr.data.model.CardSize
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
        val KEY_CARD_SIZE = stringPreferencesKey("card_size")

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
        .map { prefs -> prefs.readProfiles().map { it.config.opened() } }
        .distinctUntilChanged()

    val recentSearchesFlow: Flow<List<String>> = dataStore.data
        .map { it.readRecentSearches() }
        .distinctUntilChanged()

    val widgetSnapshotFlow: Flow<WidgetSnapshot> = dataStore.data
        .map { it.readWidgetSnapshot() }
        .distinctUntilChanged()

    val cardSizeFlow: Flow<CardSize> = dataStore.data
        .map { prefs -> CardSize.entries.find { it.name == prefs[KEY_CARD_SIZE] } ?: CardSize.LARGE }
        .distinctUntilChanged()

    suspend fun saveCardSize(size: CardSize) {
        dataStore.edit { it[KEY_CARD_SIZE] = size.name }
    }

    // Profiles are copied around with their secrets still encrypted. A secret that can't be read for a
    // moment is then only missing for that moment, instead of being overwritten with nothing.

    /** The active account as it is stored, with encrypted secrets. */
    private fun Preferences.activeProfile() = ServerProfileRecord(
        config = ServerConfig(
            serverUrl = this[KEY_SERVER_URL] ?: "",
            apiKey = this[KEY_API_KEY] ?: "",
            plexToken = this[KEY_PLEX_TOKEN]?.takeIf { it.isNotEmpty() },
            // Only Seerr was supported before this was stored
            serverType = ServerType.entries.find { it.name == this[KEY_SERVER_TYPE] } ?: ServerType.SEERR,
            userName = this[KEY_USER_NAME],
            id = this[KEY_PROFILE_ID]?.takeIf { it.isNotBlank() } ?: ServerConfig.DEFAULT_PROFILE_ID,
            name = this[KEY_PROFILE_NAME] ?: "",
            fallbackUrl = this[KEY_FALLBACK_URL] ?: ""
        ),
        session = this[KEY_SESSION]
    )

    private fun ServerConfig.opened() = copy(
        apiKey = cipher.decrypt(apiKey),
        plexToken = plexToken?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }
    )

    private fun ServerProfileRecord.sealed() = copy(
        config = config.copy(
            apiKey = config.apiKey.takeIf { it.isNotBlank() }?.let(cipher::encrypt).orEmpty(),
            plexToken = config.plexToken?.takeIf { it.isNotBlank() }?.let(cipher::encrypt)
        ),
        session = session?.takeIf { it.isNotBlank() }?.let(cipher::encrypt)
    )

    private fun Preferences.toServerConfig() = activeProfile().config.opened()

    /** All saved servers, with encrypted secrets. Version 1.2 only stored the active one. */
    private fun Preferences.readProfiles(): List<ServerProfileRecord> {
        val saved = this[KEY_SERVER_PROFILES]
            ?.let { raw -> runCatching { profilesAdapter.fromJson(raw) }.getOrNull() }
            .orEmpty()
        val active = activeProfile()
        val isMissing = active.config.isValid && saved.none { it.config.id == active.config.id }
        return if (isMissing) saved + active else saved
    }

    private fun MutablePreferences.writeProfiles(records: List<ServerProfileRecord>) {
        this[KEY_SERVER_PROFILES] = profilesAdapter.toJson(records.map { it.sealed() })
    }

    /** Makes [record] the account the app uses. */
    private fun MutablePreferences.activate(record: ServerProfileRecord) {
        if (!activeProfile().config.isSameAccountAs(record.config)) {
            forgetAlerts()
            remove(KEY_WIDGET_SNAPSHOT)
        }
        val (account, session) = record.sealed()
        this[KEY_SERVER_URL] = account.serverUrl
        this[KEY_SERVER_TYPE] = account.serverType.name
        this[KEY_PROFILE_ID] = account.id
        setOrRemove(KEY_PROFILE_NAME, account.name)
        setOrRemove(KEY_FALLBACK_URL, account.fallbackUrl)
        setOrRemove(KEY_API_KEY, account.apiKey)
        setOrRemove(KEY_PLEX_TOKEN, account.plexToken)
        setOrRemove(KEY_USER_NAME, account.userName)
        setOrRemove(KEY_SESSION, session)
    }

    /** Activates [record] and stores it with the saved servers, next to or instead of the one with its id. */
    private fun MutablePreferences.saveAccount(record: ServerProfileRecord) {
        // Read first, since the account that is active now may not be in the list yet
        val saved = readProfiles()
        activate(record)
        writeProfiles(
            when {
                saved.any { it.config.id == record.config.id } ->
                    saved.map { if (it.config.id == record.config.id) record else it }
                record.config.isValid -> saved + record
                else -> saved
            }
        )
    }

    private fun ServerConfig.isSameAccountAs(other: ServerConfig): Boolean =
        opened().copy(name = "", fallbackUrl = "") == other.opened().copy(name = "", fallbackUrl = "")

    private fun MutablePreferences.setOrRemove(key: Preferences.Key<String>, value: String?) {
        if (value.isNullOrBlank()) remove(key) else this[key] = value
    }

    private fun Preferences.readRecentSearches(): List<String> {
        val raw = this[KEY_RECENT_SEARCHES] ?: return emptyList()
        return runCatching { stringsAdapter.fromJson(raw) }.getOrNull().orEmpty()
    }

    private fun Preferences.readWidgetSnapshot(): WidgetSnapshot {
        val raw = this[KEY_WIDGET_SNAPSHOT] ?: return WidgetSnapshot()
        return runCatching { widgetAdapter.fromJson(raw) }.getOrNull() ?: WidgetSnapshot()
    }

    /** Encrypts what version 1.2 stored as plain text. */
    suspend fun encryptOldSecrets() {
        dataStore.edit { preferences ->
            val stored = preferences.activeProfile()
            if (stored.config.isValid && stored != stored.sealed()) preferences.saveAccount(stored)
        }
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
            val current = preferences.activeProfile()
            val account = ServerConfig(
                serverUrl = serverUrl.trim(),
                apiKey = apiKey.trim(),
                plexToken = plexToken?.trim() ?: if (asNewProfile) null else current.config.plexToken,
                serverType = serverType,
                id = if (asNewProfile) newProfileId() else current.config.id,
                name = profileName.trim(),
                fallbackUrl = fallbackUrl.trim()
            )
            // A session only makes sense for the account it came from
            val session = current.session.takeIf { current.config.isSameAccountAs(account) }
            preferences.saveAccount(ServerProfileRecord(account, session))
        }
    }

    suspend fun saveFallbackUrl(fallbackUrl: String) {
        dataStore.edit { preferences ->
            val current = preferences.activeProfile()
            if (!current.config.isValid) return@edit
            preferences.saveAccount(current.copy(config = current.config.copy(fallbackUrl = fallbackUrl.trim())))
        }
    }

    /**
     * Stores a completed Plex sign-in. Replaces any API key so requests run as the signed-in user.
     * With [newServer] the other saved servers stay as they are.
     */
    suspend fun savePlexSession(
        serverUrl: String,
        plexToken: String,
        session: String,
        serverType: ServerType,
        newServer: NewServer? = null
    ) = saveSignIn(
        ServerConfig(serverUrl = serverUrl.trim(), plexToken = plexToken.trim(), serverType = serverType),
        session,
        newServer
    )

    /** Stores a sign-in with an Ombi account, without the password. */
    suspend fun savePasswordSession(
        serverUrl: String,
        userName: String,
        session: String,
        newServer: NewServer? = null
    ) = saveSignIn(
        ServerConfig(serverUrl = serverUrl.trim(), userName = userName.trim(), serverType = ServerType.OMBI),
        session,
        newServer
    )

    private suspend fun saveSignIn(account: ServerConfig, session: String, newServer: NewServer?) {
        dataStore.edit { preferences ->
            val current = preferences.activeProfile().config
            val isSameServer = current.serverUrl.trimEnd('/') == account.serverUrl.trimEnd('/')
            val named = when {
                newServer != null -> account.copy(
                    id = newProfileId(),
                    name = newServer.name.trim(),
                    fallbackUrl = newServer.fallbackUrl.trim()
                )
                isSameServer -> account.copy(id = current.id, name = current.name, fallbackUrl = current.fallbackUrl)
                else -> account.copy(id = current.id)
            }
            preferences.saveAccount(ServerProfileRecord(named, session))
        }
    }

    private fun newProfileId(): String = UUID.randomUUID().toString()

    suspend fun switchProfile(profileId: String) {
        dataStore.edit { preferences ->
            val target = preferences.readProfiles().firstOrNull { it.config.id == profileId } ?: return@edit
            preferences.saveAccount(target)
        }
    }

    suspend fun deleteProfile(profileId: String) {
        dataStore.edit { it.removeProfile(profileId) }
    }

    /** When the active server is removed, the next saved one takes its place. */
    private fun MutablePreferences.removeProfile(profileId: String) {
        val isActive = activeProfile().config.id == profileId
        val remaining = readProfiles().filterNot { it.config.id == profileId }
        if (isActive) {
            val next = remaining.firstOrNull()
            if (next != null) activate(next) else clearActiveAccount()
        }
        writeProfiles(remaining)
    }

    /** Stores a renewed session for [profileId], even if the user has switched to another server since. */
    suspend fun saveSession(session: String, profileId: String? = null) {
        dataStore.edit { preferences ->
            val target = preferences.findProfile(profileId) ?: return@edit
            val updated = target.copy(session = session)
            if (preferences.activeProfile().config.id == target.config.id) {
                preferences.saveAccount(updated)
            } else {
                preferences.writeProfiles(
                    preferences.readProfiles().map { if (it.config.id == target.config.id) updated else it }
                )
            }
        }
    }

    suspend fun getSessionOnce(profileId: String? = null): String? =
        dataStore.data.first().findProfile(profileId)?.session?.let(cipher::decrypt)?.takeIf { it.isNotEmpty() }

    /** The active account without a [profileId]. */
    private fun Preferences.findProfile(profileId: String?): ServerProfileRecord? {
        val active = activeProfile()
        return if (profileId == null || profileId == active.config.id) {
            active
        } else {
            readProfiles().find { it.config.id == profileId }
        }
    }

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
            val current = preferences.activeProfile()
            preferences.saveAccount(current.copy(config = current.config.copy(plexToken = token.trim())))
        }
    }

    suspend fun clearPlexToken() {
        dataStore.edit { preferences ->
            val current = preferences.activeProfile()
            preferences.saveAccount(current.copy(config = current.config.copy(plexToken = null), session = null))
        }
    }

    /** Signs out of the active server. */
    suspend fun clearConfig() {
        dataStore.edit { preferences ->
            preferences.removeProfile(preferences.activeProfile().config.id)
            preferences.remove(KEY_RECENT_SEARCHES)
        }
    }

    suspend fun getServerConfigOnce(): ServerConfig = serverConfigFlow.first()
}
