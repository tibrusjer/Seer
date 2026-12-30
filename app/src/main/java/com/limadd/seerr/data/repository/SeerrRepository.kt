package com.limadd.seerr.data.repository

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.data.model.PlexPinResponse
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.PushSubscription
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.User
import kotlinx.coroutines.flow.Flow

/** Everything the app needs from a request server. The models follow Seerr's API. */
interface SeerrRepository {

    val serverConfig: Flow<ServerConfig>

    /** Emits when requests were created, approved or declined, so open screens can reload. */
    val requestChanges: Flow<Unit>

    /** Whether the server has this device registered for push messages. */
    val isPushRegistered: Flow<Boolean>

    suspend fun getServerConfigOnce(): ServerConfig

    suspend fun saveServerConfig(serverUrl: String, apiKey: String, plexToken: String? = null)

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

    suspend fun authenticateWithPlex(serverUrl: String, authToken: String): Result<User>

    /** Signs in with an account on the server itself. The password isn't stored. */
    suspend fun signInWithPassword(serverUrl: String, userName: String, password: String): Result<User>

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

    suspend fun declineRequest(requestId: Int): Result<MediaRequest>

    suspend fun getTrending(page: Int = 1): Result<MediaSearchResponse>

    suspend fun getDiscoverMovies(page: Int = 1): Result<MediaSearchResponse>

    suspend fun getDiscoverTv(page: Int = 1): Result<MediaSearchResponse>

    suspend fun searchMedia(query: String, page: Int = 1): Result<MediaSearchResponse>

    suspend fun getMovieDetails(id: Int): Result<MediaDetails>

    suspend fun getTvDetails(id: Int): Result<MediaDetails>

    suspend fun createRequest(request: MediaRequestCreateRequest): Result<MediaRequestCreateResponse>
}
