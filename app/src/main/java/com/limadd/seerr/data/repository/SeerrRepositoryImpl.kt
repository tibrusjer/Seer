package com.limadd.seerr.data.repository

import com.limadd.seerr.data.local.NewServer
import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.local.WidgetSnapshot
import com.limadd.seerr.data.model.CardSize
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaIssueCreateRequest
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.data.model.PlexAuthRequest
import com.limadd.seerr.data.model.PlexPinResponse
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.PushSubscription
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.model.ServiceServerDetails
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.remote.PlexApiService
import com.limadd.seerr.data.remote.RetrofitClient
import com.limadd.seerr.data.remote.SeerrApiService
import com.limadd.seerr.data.remote.sessionCookie
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import retrofit2.Response

/** Talks to Seerr. */
class SeerrRepositoryImpl(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val apiService: SeerrApiService = RetrofitClient.createApiService(userPreferencesRepository),
    private val plexApiService: PlexApiService = RetrofitClient.createPlexApiService()
) : SeerrRepository {

    companion object {
        private val errorAdapter = Moshi.Builder().build().adapter(ServerError::class.java)

        // Shared by all instances: notification buttons and push messages have their own
        private val changes = MutableSharedFlow<Unit>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )

        fun notifyRequestsChanged() {
            changes.tryEmit(Unit)
        }
    }

    override val serverConfig: Flow<ServerConfig>
        get() = userPreferencesRepository.serverConfigFlow

    override val serverProfiles: Flow<List<ServerConfig>>
        get() = userPreferencesRepository.serverProfilesFlow

    override val recentSearches: Flow<List<String>>
        get() = userPreferencesRepository.recentSearchesFlow

    override val cardSize: Flow<CardSize>
        get() = userPreferencesRepository.cardSizeFlow

    override val requestChanges: Flow<Unit> = changes

    override val isPushRegistered: Flow<Boolean>
        get() = userPreferencesRepository.isPushRegisteredFlow

    override suspend fun getServerConfigOnce(): ServerConfig =
        userPreferencesRepository.getServerConfigOnce()

    override suspend fun saveServerConfig(
        serverUrl: String,
        apiKey: String,
        plexToken: String?,
        fallbackUrl: String,
        profileName: String,
        asNewProfile: Boolean
    ) {
        userPreferencesRepository.saveServerConfig(
            serverUrl = serverUrl,
            apiKey = apiKey,
            plexToken = plexToken,
            serverType = ServerType.SEERR,
            fallbackUrl = fallbackUrl,
            profileName = profileName,
            asNewProfile = asNewProfile
        )
    }

    override suspend fun saveFallbackUrl(fallbackUrl: String) {
        userPreferencesRepository.saveFallbackUrl(fallbackUrl)
    }

    override suspend fun switchProfile(profileId: String) {
        userPreferencesRepository.switchProfile(profileId)
    }

    override suspend fun deleteProfile(profileId: String) {
        userPreferencesRepository.deleteProfile(profileId)
    }

    override suspend fun addRecentSearch(query: String) {
        userPreferencesRepository.addRecentSearch(query)
    }

    override suspend fun clearRecentSearches() {
        userPreferencesRepository.clearRecentSearches()
    }

    override suspend fun saveCardSize(size: CardSize) {
        userPreferencesRepository.saveCardSize(size)
    }

    override suspend fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        userPreferencesRepository.saveWidgetSnapshot(snapshot)
    }

    override suspend fun savePlexToken(token: String) {
        userPreferencesRepository.savePlexToken(token)
    }

    override suspend fun clearPlexToken() {
        userPreferencesRepository.clearPlexToken()
    }

    override suspend fun clearServerConfig() {
        userPreferencesRepository.clearConfig()
    }

    override suspend fun testConnection(serverUrl: String, apiKey: String, plexToken: String?): Result<User> {
        return withContext(Dispatchers.IO) {
            try {
                val testService = RetrofitClient.createTestApiService(serverUrl, apiKey)
                val response = if (apiKey.isNotBlank()) {
                    testService.getAuthMe()
                } else {
                    testService.authenticateWithPlex(PlexAuthRequest(authToken = plexToken.orEmpty()))
                }
                val user = response.body()
                if (response.isSuccessful && user != null) {
                    Result.success(user)
                } else {
                    Result.failure(httpError(response))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun createPlexPin(): Result<PlexPinResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val clientId = userPreferencesRepository.getOrCreatePlexClientId()
                val response = plexApiService.createPin(clientIdentifier = clientId)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Result.success(body)
                } else {
                    Result.failure(Exception("Failed to create Plex PIN: HTTP ${response.code()} - ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun checkPlexPin(pinId: Long): Result<PlexPinResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val clientId = userPreferencesRepository.getOrCreatePlexClientId()
                val response = plexApiService.checkPin(pinId, clientIdentifier = clientId)
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    Result.success(body)
                } else {
                    Result.failure(Exception("Failed to check Plex PIN: HTTP ${response.code()} - ${response.message()}"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    // ServerRepository looks for every kind of server
    override suspend fun findServer(authToken: String): String? = null

    override suspend fun authenticateWithPlex(
        serverUrl: String,
        authToken: String,
        newServer: NewServer?
    ): Result<User> {
        return withContext(Dispatchers.IO) {
            try {
                val response = RetrofitClient.createTestApiService(serverUrl)
                    .authenticateWithPlex(PlexAuthRequest(authToken = authToken))
                val user = response.body()
                val sessionCookie = response.headers().sessionCookie()
                when {
                    !response.isSuccessful || user == null -> Result.failure(httpError(response))
                    sessionCookie == null -> Result.failure(Exception("The Seerr server did not return a session"))
                    else -> {
                        userPreferencesRepository.savePlexSession(
                            serverUrl, authToken, sessionCookie, ServerType.SEERR, newServer
                        )
                        Result.success(user)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun signInWithPassword(
        serverUrl: String,
        userName: String,
        password: String,
        newServer: NewServer?
    ): Result<User> =
        Result.failure(Exception("This is a Seerr server. Sign in with Plex or use an API key."))

    private fun httpError(response: Response<*>): Exception {
        val serverMessage = try {
            response.errorBody()?.string()?.let { errorAdapter.fromJson(it) }?.message
        } catch (_: Exception) {
            null // Not every error comes from Seerr itself, e.g. a proxy in front of it
        }
        return Exception(
            when {
                response.code() == 401 -> "Access denied by the Seerr server. Check your sign-in and permissions."
                !serverMessage.isNullOrBlank() -> serverMessage
                response.code() == 403 -> "Access denied by the Seerr server. Check your sign-in and permissions."
                else -> "Seerr server error: HTTP ${response.code()}"
            }
        )
    }

    private suspend fun <T : Any> apiCall(call: suspend () -> Response<T>): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                val response = call()
                val body = response.body()
                if (response.isSuccessful && body != null) Result.success(body) else Result.failure(httpError(response))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun emptyApiCall(call: suspend () -> Response<Unit>): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val response = call()
                if (response.isSuccessful) Result.success(Unit) else Result.failure(httpError(response))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun getServerSettings(): Result<PublicSettings> = apiCall { apiService.getPublicSettings() }

    override suspend fun registerPushSubscription(subscription: PushSubscription): Result<Unit> =
        emptyApiCall { apiService.registerPushSubscription(subscription) }

    override suspend fun getCurrentUser(): Result<User> = apiCall { apiService.getAuthMe() }

    override suspend fun getAllRequests(
        take: Int,
        skip: Int,
        filter: String?,
        requestedBy: Int?
    ): Result<List<MediaRequest>> {
        if (!getServerConfigOnce().isValid) return Result.success(emptyList())
        return apiCall {
            apiService.getRequests(take = take, skip = skip, filter = filter, requestedBy = requestedBy)
        }.map { it.results }
    }

    override suspend fun getRequestCount(): Result<RequestCountResponse> {
        if (!getServerConfigOnce().isValid) return Result.success(RequestCountResponse(pending = 0))
        return apiCall { apiService.getRequestCount() }
    }

    override suspend fun getRequestById(requestId: Int): Result<MediaRequest> =
        apiCall { apiService.getRequestById(requestId) }

    override suspend fun approveRequest(requestId: Int): Result<MediaRequest> =
        apiCall { apiService.approveRequest(requestId) }
            .onSuccess { onDecided(requestId, RequestProgress.APPROVED) }

    override suspend fun declineRequest(requestId: Int, reason: String?): Result<MediaRequest> =
        apiCall { apiService.declineRequest(requestId) }
            .onSuccess { onDecided(requestId, RequestProgress.DECLINED) }

    override suspend fun deleteRequest(requestId: Int): Result<Unit> =
        emptyApiCall { apiService.deleteRequest(requestId) }
            .onSuccess { notifyRequestsChanged() }

    private suspend fun onDecided(requestId: Int, progress: RequestProgress) {
        // Nobody needs a notification about their own decision
        userPreferencesRepository.saveRequestProgress(requestId, progress)
        notifyRequestsChanged()
    }

    override suspend fun getTrending(page: Int): Result<MediaSearchResponse> = browse { apiService.getTrending(page) }

    override suspend fun getDiscoverMovies(page: Int): Result<MediaSearchResponse> =
        browse { apiService.getDiscoverMovies(page) }

    override suspend fun getUpcomingMovies(page: Int): Result<MediaSearchResponse> =
        browse { apiService.getUpcomingMovies(page) }

    override suspend fun getDiscoverTv(page: Int): Result<MediaSearchResponse> =
        browse { apiService.getDiscoverTv(page) }

    override suspend fun getGenres(mediaType: String): Result<List<Genre>> {
        if (!getServerConfigOnce().isValid) return Result.success(emptyList())
        return apiCall {
            if (mediaType == "tv") apiService.getTvGenres() else apiService.getMovieGenres()
        }
    }

    override suspend fun discoverByGenre(mediaType: String, genreId: Int, page: Int): Result<MediaSearchResponse> =
        browse {
            if (mediaType == "tv") {
                apiService.getTvByGenre(genreId, page)
            } else {
                apiService.getMoviesByGenre(genreId, page)
            }
        }

    override suspend fun searchMedia(query: String, page: Int): Result<MediaSearchResponse> =
        browse { apiService.searchMedia(query, page) }

    private suspend fun browse(call: suspend () -> Response<MediaSearchResponse>): Result<MediaSearchResponse> =
        if (getServerConfigOnce().isValid) apiCall(call) else Result.success(MediaSearchResponse())

    override suspend fun getMovieDetails(id: Int): Result<MediaDetails> = apiCall { apiService.getMovieDetails(id) }

    override suspend fun getTvDetails(id: Int): Result<MediaDetails> = apiCall { apiService.getTvDetails(id) }

    override suspend fun getRecommendations(mediaId: Int, mediaType: String): Result<List<MediaResult>> {
        if (!getServerConfigOnce().isValid) return Result.success(emptyList())
        val isTv = mediaType == "tv"
        val recommended = apiCall {
            if (isTv) apiService.getTvRecommendations(mediaId) else apiService.getMovieRecommendations(mediaId)
        }.map { it.results }
        if (recommended.getOrNull()?.isNotEmpty() == true) return recommended
        return apiCall {
            if (isTv) apiService.getSimilarTv(mediaId) else apiService.getSimilarMovies(mediaId)
        }.map { it.results }
    }

    override suspend fun getPersonCredits(personId: Int): Result<List<MediaResult>> {
        if (!getServerConfigOnce().isValid) return Result.success(emptyList())
        return apiCall { apiService.getPersonCredits(personId) }.map { response ->
            response.cast
                .filter { it.id != null && it.effectiveMediaType in setOf("movie", "tv") }
                .distinctBy { it.effectiveMediaType to it.id }
                .sortedByDescending { it.popularity ?: 0.0 }
        }
    }

    override suspend fun getServiceServers(mediaType: String, is4k: Boolean): Result<List<ServiceServerDetails>> {
        if (!getServerConfigOnce().isValid) return Result.success(emptyList())
        val isTv = mediaType == "tv"
        return apiCall {
            if (isTv) apiService.getSonarrServers() else apiService.getRadarrServers()
        }.mapCatching { servers ->
            val matching = servers.filter { it.is4k == is4k }
            coroutineScope {
                matching.map { server ->
                    async {
                        apiCall {
                            if (isTv) apiService.getSonarrServerDetails(server.id)
                            else apiService.getRadarrServerDetails(server.id)
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }
        }
    }

    override suspend fun reportIssue(mediaInfoId: Int, issueType: Int, message: String): Result<Unit> =
        emptyApiCall {
            apiService.createIssue(MediaIssueCreateRequest(issueType = issueType, message = message.trim(), mediaId = mediaInfoId))
        }

    override suspend fun createRequest(request: MediaRequestCreateRequest): Result<MediaRequestCreateResponse> =
        apiCall { apiService.createRequest(request) }.mapCatching { created ->
            // Seerr answers 202 with only a message when there was nothing left to request
            if (created.id == null) throw Exception(created.message ?: "Nothing was requested")
            created
        }.onSuccess { notifyRequestsChanged() }
}

/** The body Seerr sends along with an error status. */
@JsonClass(generateAdapter = true)
internal data class ServerError(
    @param:Json(name = "message") val message: String? = null
)
