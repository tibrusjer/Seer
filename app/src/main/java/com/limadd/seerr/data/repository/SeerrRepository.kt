package com.limadd.seerr.data.repository

import com.limadd.seerr.data.local.NewServer
import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.WidgetSnapshot
import com.limadd.seerr.data.model.CardSize
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.data.model.PlexPinResponse
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.PushSubscription
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.ServiceServerDetails
import com.limadd.seerr.data.model.User
import kotlinx.coroutines.flow.Flow

/** Everything the app needs from a request server. The models follow Seerr's API. */
interface SeerrRepository {

    val serverConfig: Flow<ServerConfig>

    val serverProfiles: Flow<List<ServerConfig>>

    val recentSearches: Flow<List<String>>

    val cardSize: Flow<CardSize>

    /** Emits when requests were created, approved, declined or cancelled, so open screens can reload. */
    val requestChanges: Flow<Unit>

    /** Whether the server has this device registered for push messages. */
    val isPushRegistered: Flow<Boolean>

    suspend fun getServerConfigOnce(): ServerConfig

    suspend fun saveServerConfig(
        serverUrl: String,
        apiKey: String,
        plexToken: String? = null,
        fallbackUrl: String = "",
        profileName: String = "",
        asNewProfile: Boolean = false
    )

    suspend fun saveFallbackUrl(fallbackUrl: String)

    suspend fun switchProfile(profileId: String)

    suspend fun deleteProfile(profileId: String)

    suspend fun addRecentSearch(query: String)

    suspend fun clearRecentSearches()

    suspend fun saveCardSize(size: CardSize)

    suspend fun saveWidgetSnapshot(snapshot: WidgetSnapshot)

    suspend fun savePlexToken(token: String)

    suspend fun clearPlexToken()

    suspend fun clearServerConfig()

    suspend fun testConnection(serverUrl: String, apiKey: String = "", plexToken: String? = null): Result<User>

    suspend fun createPlexPin(): Result<PlexPinResponse>

    suspend fun checkPlexPin(pinId: Long): Result<PlexPinResponse>

    /**
     * Looks for a request server on the machines that run the user's Plex servers. Null when none was found.
     */
    suspend fun findServer(authToken: String): String?

    /** Replaces the active account, or adds one next to the saved ones with [newServer]. */
    suspend fun authenticateWithPlex(
        serverUrl: String,
        authToken: String,
        newServer: NewServer? = null
    ): Result<User>

    /** Signs in with an account on the server itself. The password isn't stored. */
    suspend fun signInWithPassword(
        serverUrl: String,
        userName: String,
        password: String,
        newServer: NewServer? = null
    ): Result<User>

    suspend fun getCurrentUser(): Result<User>

    suspend fun getServerSettings(): Result<PublicSettings>

    suspend fun registerPushSubscription(subscription: PushSubscription): Result<Unit>

    suspend fun getAllRequests(
        take: Int = 20,
        skip: Int = 0,
        filter: String? = "pending",
        requestedBy: Int? = null
    ): Result<List<MediaRequest>>

    suspend fun getRequestCount(): Result<RequestCountResponse>

    suspend fun getRequestById(requestId: Int): Result<MediaRequest>

    suspend fun approveRequest(requestId: Int): Result<MediaRequest>

    suspend fun declineRequest(requestId: Int, reason: String? = null): Result<MediaRequest>

    suspend fun deleteRequest(requestId: Int): Result<Unit>

    suspend fun getTrending(page: Int = 1): Result<MediaSearchResponse>

    suspend fun getDiscoverMovies(page: Int = 1): Result<MediaSearchResponse>

    suspend fun getUpcomingMovies(page: Int = 1): Result<MediaSearchResponse>

    suspend fun getDiscoverTv(page: Int = 1): Result<MediaSearchResponse>

    suspend fun getGenres(mediaType: String): Result<List<Genre>>

    suspend fun discoverByGenre(mediaType: String, genreId: Int, page: Int = 1): Result<MediaSearchResponse>

    suspend fun searchMedia(query: String, page: Int = 1): Result<MediaSearchResponse>

    suspend fun getMovieDetails(id: Int): Result<MediaDetails>

    suspend fun getTvDetails(id: Int): Result<MediaDetails>

    suspend fun getRecommendations(mediaId: Int, mediaType: String): Result<List<MediaResult>>

    suspend fun getPersonCredits(personId: Int): Result<List<MediaResult>>

    suspend fun getServiceServers(mediaType: String, is4k: Boolean): Result<List<ServiceServerDetails>>

    suspend fun reportIssue(mediaInfoId: Int, issueType: Int, message: String): Result<Unit>

    suspend fun createRequest(request: MediaRequestCreateRequest): Result<MediaRequestCreateResponse>
}
