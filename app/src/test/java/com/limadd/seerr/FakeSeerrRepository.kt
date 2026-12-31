package com.limadd.seerr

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
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.model.ServiceServerDetails
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.repository.SeerrRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSeerrRepository : SeerrRepository {

    val serverConfigFlow = MutableStateFlow(ServerConfig())
    val serverProfilesFlow = MutableStateFlow<List<ServerConfig>>(emptyList())
    val recentSearchesFlow = MutableStateFlow<List<String>>(emptyList())
    override val serverConfig: Flow<ServerConfig> get() = serverConfigFlow
    override val serverProfiles: Flow<List<ServerConfig>> get() = serverProfilesFlow
    override val recentSearches: Flow<List<String>> get() = recentSearchesFlow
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
    var getAllRequestsHandler: (suspend (take: Int, skip: Int, filter: String?, requestedBy: Int?) -> Result<List<MediaRequest>>)? = null
    var getAllRequestsResult: Result<List<MediaRequest>> = Result.success(emptyList())
    var getRequestCountResult: Result<RequestCountResponse> = Result.success(RequestCountResponse(pending = 0))
    var getRequestByIdResult: Result<MediaRequest>? = null
    var approveRequestResult: Result<MediaRequest>? = null
    var declineRequestResult: Result<MediaRequest>? = null
    var deleteRequestResult: Result<Unit> = Result.success(Unit)

    var getTrendingResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var getDiscoverMoviesResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var getUpcomingMoviesResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var getDiscoverTvResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var getMovieGenresResult: Result<List<Genre>> = Result.success(emptyList())
    var getTvGenresResult: Result<List<Genre>> = Result.success(emptyList())
    var discoverByGenreHandler: (suspend (mediaType: String, genreId: Int, page: Int) -> Result<MediaSearchResponse>)? = null
    var searchMediaResult: Result<MediaSearchResponse> = Result.success(MediaSearchResponse())
    var getMovieDetailsResult: Result<MediaDetails>? = null
    var getTvDetailsResult: Result<MediaDetails>? = null
    var getRecommendationsResult: Result<List<MediaResult>> = Result.success(emptyList())
    var getPersonCreditsResult: Result<List<MediaResult>> = Result.success(emptyList())
    var getServiceServersHandler: (suspend (mediaType: String, is4k: Boolean) -> Result<List<ServiceServerDetails>>)? = null
    var reportIssueResult: Result<Unit> = Result.success(Unit)
    var createRequestResult: Result<MediaRequestCreateResponse>? = null

    var foundServer: String? = null
    var signInWithPasswordResult: Result<User> = Result.success(User(id = 1, username = "bob"))
    val approveCalls = mutableListOf<Int>()
    val declineCalls = mutableListOf<Int>()
    val declineReasons = mutableMapOf<Int, String?>()
    val deleteCalls = mutableListOf<Int>()
    val reportIssueCalls = mutableListOf<Triple<Int, Int, String>>()
    val savedWidgetSnapshots = mutableListOf<WidgetSnapshot>()
    val createRequestCalls = mutableListOf<MediaRequestCreateRequest>()
    var lastSearchQuery: String? = null
    var savedServerUrl: String? = null
    var savedApiKey: String? = null
    var savedPlexToken: String? = null
    var savedFallbackUrl: String? = null
    var clearConfigCalled = false
    var addedServer: NewServer? = null
    var switchProfileError: Exception? = null
    var clearPlexTokenCalled = false

    override suspend fun getServerConfigOnce(): ServerConfig = serverConfigFlow.value

    override suspend fun saveServerConfig(
        serverUrl: String,
        apiKey: String,
        plexToken: String?,
        fallbackUrl: String,
        profileName: String,
        asNewProfile: Boolean
    ) {
        savedServerUrl = serverUrl
        savedApiKey = apiKey
        savedPlexToken = plexToken
        savedFallbackUrl = fallbackUrl
        val current = serverConfigFlow.value
        val updated = current.copy(
            serverUrl = serverUrl,
            apiKey = apiKey,
            plexToken = plexToken,
            fallbackUrl = fallbackUrl,
            name = profileName,
            id = if (asNewProfile) "profile-${serverProfilesFlow.value.size + 1}" else current.id
        )
        serverConfigFlow.value = updated
        val remaining = serverProfilesFlow.value.filterNot { it.id == updated.id }
        serverProfilesFlow.value = remaining + updated
    }

    override suspend fun saveFallbackUrl(fallbackUrl: String) {
        savedFallbackUrl = fallbackUrl
        serverConfigFlow.value = serverConfigFlow.value.copy(fallbackUrl = fallbackUrl)
    }

    override suspend fun switchProfile(profileId: String) {
        switchProfileError?.let { throw it }
        serverProfilesFlow.value.firstOrNull { it.id == profileId }?.let {
            serverConfigFlow.value = it
        }
    }

    override suspend fun deleteProfile(profileId: String) {
        val remaining = serverProfilesFlow.value.filterNot { it.id == profileId }
        serverProfilesFlow.value = remaining
        if (serverConfigFlow.value.id == profileId) {
            serverConfigFlow.value = remaining.firstOrNull() ?: ServerConfig()
        }
    }

    override suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        recentSearchesFlow.value = (listOf(trimmed) + recentSearchesFlow.value.filterNot {
            it.equals(trimmed, ignoreCase = true)
        }).take(8)
    }

    override suspend fun clearRecentSearches() {
        recentSearchesFlow.value = emptyList()
    }

    override val cardSize = MutableStateFlow(CardSize.LARGE)

    override suspend fun saveCardSize(size: CardSize) {
        cardSize.value = size
    }

    override suspend fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        savedWidgetSnapshots.add(snapshot)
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

    override suspend fun signInWithPassword(
        serverUrl: String,
        userName: String,
        password: String,
        newServer: NewServer?
    ): Result<User> =
        signInWithPasswordResult.onSuccess {
            serverConfigFlow.value =
                ServerConfig(serverUrl = serverUrl, serverType = ServerType.OMBI, userName = userName)
        }

    override suspend fun authenticateWithPlex(serverUrl: String, authToken: String, newServer: NewServer?): Result<User> {
        addedServer = newServer
        return authenticateWithPlexResult.onSuccess {
            saveServerConfig(serverUrl, "", authToken, asNewProfile = newServer != null)
        }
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
        return getAllRequestsHandler?.invoke(take, skip, filter, requestedBy) ?: getAllRequestsResult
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

    override suspend fun declineRequest(requestId: Int, reason: String?): Result<MediaRequest> {
        declineCalls.add(requestId)
        declineReasons[requestId] = reason
        return declineRequestResult ?: Result.success(MediaRequest(id = requestId, status = 3))
    }

    override suspend fun deleteRequest(requestId: Int): Result<Unit> {
        deleteCalls.add(requestId)
        return deleteRequestResult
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

    override suspend fun getUpcomingMovies(page: Int): Result<MediaSearchResponse> {
        return getUpcomingMoviesResult
    }

    override suspend fun getDiscoverTv(page: Int): Result<MediaSearchResponse> {
        return discoverTvHandler?.invoke(page) ?: getDiscoverTvResult
    }

    override suspend fun getGenres(mediaType: String): Result<List<Genre>> =
        if (mediaType == "tv") getTvGenresResult else getMovieGenresResult

    override suspend fun discoverByGenre(mediaType: String, genreId: Int, page: Int): Result<MediaSearchResponse> =
        discoverByGenreHandler?.invoke(mediaType, genreId, page) ?: Result.success(MediaSearchResponse())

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

    override suspend fun getRecommendations(mediaId: Int, mediaType: String): Result<List<MediaResult>> =
        getRecommendationsResult

    override suspend fun getPersonCredits(personId: Int): Result<List<MediaResult>> =
        getPersonCreditsResult

    override suspend fun getServiceServers(mediaType: String, is4k: Boolean): Result<List<ServiceServerDetails>> =
        getServiceServersHandler?.invoke(mediaType, is4k) ?: Result.success(emptyList())

    override suspend fun reportIssue(mediaInfoId: Int, issueType: Int, message: String): Result<Unit> {
        reportIssueCalls.add(Triple(mediaInfoId, issueType, message))
        return reportIssueResult
    }

    override suspend fun createRequest(request: MediaRequestCreateRequest): Result<MediaRequestCreateResponse> {
        createRequestCalls.add(request)
        return createRequestResult ?: Result.success(MediaRequestCreateResponse(id = 123, status = 1))
    }
}
