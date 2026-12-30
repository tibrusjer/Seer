package com.limadd.seerr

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
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.repository.SeerrRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSeerrRepository : SeerrRepository {

    val serverConfigFlow = MutableStateFlow(ServerConfig())
    override val serverConfig: Flow<ServerConfig> get() = serverConfigFlow
    override val requestChanges = MutableSharedFlow<Unit>()
    override val isPushRegistered = MutableStateFlow(false)

    /** An admin, unless a test needs someone else. */
    var currentUserResult: Result<User> = Result.success(User(id = 1, username = "TestUser", permissions = 2))
    var serverSettingsResult: Result<PublicSettings> = Result.success(PublicSettings())

    var testConnectionResult: Result<User> = Result.success(User(id = 1, username = "TestUser"))
    var createPlexPinResult: Result<PlexPinResponse> = Result.success(PlexPinResponse(id = 12345, code = "ABCD"))
    var checkPlexPinResult: Result<PlexPinResponse> = Result.success(PlexPinResponse(id = 12345, code = "ABCD", authToken = "valid_plex_token"))
    var authenticateWithPlexResult: Result<User> = Result.success(User(id = 1, username = "PlexUser"))

    /** The filter and requestedBy of each call to getAllRequests. */
    val requestQueries = mutableListOf<Pair<String?, Int?>>()
    var getAllRequestsResult: Result<List<MediaRequest>> = Result.success(emptyList())
    var getRequestCountResult: Result<RequestCountResponse> = Result.success(RequestCountResponse(pending = 0))
    var getRequestByIdResult: Result<MediaRequest>? = null
    var approveRequestResult: Result<MediaRequest>? = null
    var declineRequestResult: Result<MediaRequest>? = null

    var getTrendingResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var getDiscoverMoviesResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var getDiscoverTvResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var searchMediaResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var getMovieDetailsResult: Result<MediaDetails>? = null
    var getTvDetailsResult: Result<MediaDetails>? = null
    var createRequestResult: Result<MediaRequestCreateResponse>? = null

    var foundServer: String? = null
    var signInWithPasswordResult: Result<User> = Result.success(User(id = 1, username = "bob"))
    val approveCalls = mutableListOf<Int>()
    val declineCalls = mutableListOf<Int>()
    val createRequestCalls = mutableListOf<MediaRequestCreateRequest>()
    var lastSearchQuery: String? = null
    var savedServerUrl: String? = null
    var savedApiKey: String? = null
    var savedPlexToken: String? = null
    var clearConfigCalled = false
    var clearPlexTokenCalled = false

    override suspend fun getServerConfigOnce(): ServerConfig = serverConfigFlow.value

    override suspend fun saveServerConfig(serverUrl: String, apiKey: String, plexToken: String?) {
        savedServerUrl = serverUrl
        savedApiKey = apiKey
        savedPlexToken = plexToken
        val updated = serverConfigFlow.value.copy(
            serverUrl = serverUrl,
            apiKey = apiKey,
            plexToken = plexToken
        )
        serverConfigFlow.value = updated
    }

    override suspend fun savePlexToken(token: String) {
        savedPlexToken = token
        val updated = serverConfigFlow.value.copy(plexToken = token)
        serverConfigFlow.value = updated
    }

    override suspend fun clearPlexToken() {
        clearPlexTokenCalled = true
        val updated = serverConfigFlow.value.copy(plexToken = null)
        serverConfigFlow.value = updated
    }

    override suspend fun clearServerConfig() {
        clearConfigCalled = true
        serverConfigFlow.value = ServerConfig()
    }

    override suspend fun testConnection(serverUrl: String, apiKey: String, plexToken: String?): Result<User> {
        return testConnectionResult
    }

    override suspend fun createPlexPin(): Result<PlexPinResponse> {
        return createPlexPinResult
    }

    override suspend fun checkPlexPin(pinId: Long): Result<PlexPinResponse> {
        return checkPlexPinResult
    }

    override suspend fun findServer(authToken: String): String? = foundServer

    override suspend fun signInWithPassword(serverUrl: String, userName: String, password: String): Result<User> =
        signInWithPasswordResult.onSuccess {
            serverConfigFlow.value =
                ServerConfig(serverUrl = serverUrl, serverType = ServerType.OMBI, userName = userName)
        }

    override suspend fun authenticateWithPlex(serverUrl: String, authToken: String): Result<User> {
        return authenticateWithPlexResult.onSuccess { saveServerConfig(serverUrl, "", authToken) }
    }

    override suspend fun getCurrentUser(): Result<User> = currentUserResult

    override suspend fun getServerSettings(): Result<PublicSettings> = serverSettingsResult

    override suspend fun registerPushSubscription(subscription: PushSubscription): Result<Unit> = Result.success(Unit)

    override suspend fun getAllRequests(
        take: Int,
        skip: Int,
        filter: String?,
        requestedBy: Int?
    ): Result<List<MediaRequest>> {
        requestQueries.add(filter to requestedBy)
        return getAllRequestsResult
    }

    override suspend fun getRequestCount(): Result<RequestCountResponse> {
        return getRequestCountResult
    }

    override suspend fun getRequestById(requestId: Int): Result<MediaRequest> {
        return getRequestByIdResult ?: Result.success(MediaRequest(id = requestId))
    }

    override suspend fun approveRequest(requestId: Int): Result<MediaRequest> {
        approveCalls.add(requestId)
        return approveRequestResult ?: Result.success(MediaRequest(id = requestId, status = 2))
    }

    override suspend fun declineRequest(requestId: Int): Result<MediaRequest> {
        declineCalls.add(requestId)
        return declineRequestResult ?: Result.success(MediaRequest(id = requestId, status = 3))
    }

    var discoverMoviesHandler: (suspend (Int) -> Result<MediaSearchResponse>)? = null
    var discoverTvHandler: (suspend (Int) -> Result<MediaSearchResponse>)? = null
    var searchMediaHandler: (suspend (String, Int) -> Result<MediaSearchResponse>)? = null
    val movieDetailsCalls = mutableListOf<Int>()
    val tvDetailsCalls = mutableListOf<Int>()

    override suspend fun getTrending(page: Int): Result<MediaSearchResponse> {
        return getTrendingResult
    }

    override suspend fun getDiscoverMovies(page: Int): Result<MediaSearchResponse> {
        return discoverMoviesHandler?.invoke(page) ?: getDiscoverMoviesResult
    }

    override suspend fun getDiscoverTv(page: Int): Result<MediaSearchResponse> {
        return discoverTvHandler?.invoke(page) ?: getDiscoverTvResult
    }

    override suspend fun searchMedia(query: String, page: Int): Result<MediaSearchResponse> {
        lastSearchQuery = query
        return searchMediaHandler?.invoke(query, page) ?: searchMediaResult
    }

    override suspend fun getMovieDetails(id: Int): Result<MediaDetails> {
        movieDetailsCalls.add(id)
        return getMovieDetailsResult ?: Result.success(MediaDetails(id = id, title = "Movie #$id"))
    }

    override suspend fun getTvDetails(id: Int): Result<MediaDetails> {
        tvDetailsCalls.add(id)
        return getTvDetailsResult ?: Result.success(MediaDetails(id = id, name = "TV #$id"))
    }

    override suspend fun createRequest(request: MediaRequestCreateRequest): Result<MediaRequestCreateResponse> {
        createRequestCalls.add(request)
        return createRequestResult ?: Result.success(MediaRequestCreateResponse(id = 123, status = 1))
    }
}
