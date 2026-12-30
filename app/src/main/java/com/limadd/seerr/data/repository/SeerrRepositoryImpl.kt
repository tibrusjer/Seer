package com.limadd.seerr.data.repository

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.Cast
import com.limadd.seerr.data.model.Credits
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaInfo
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
import com.limadd.seerr.data.model.Season
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.model.localServerHosts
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.Response
import kotlin.time.Duration.Companion.seconds

class SeerrRepositoryImpl(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val apiService: SeerrApiService = RetrofitClient.createApiService(userPreferencesRepository),
    private val plexApiService: PlexApiService = RetrofitClient.createPlexApiService()
) : SeerrRepository {

    companion object {
        private const val SEERR_DEFAULT_PORT = 5055
        private val SERVER_PROBE_TIMEOUT = 5.seconds

        private val errorAdapter = Moshi.Builder().build().adapter(ServerError::class.java)

        // Shared by all instances: notification buttons and push messages have their own
        private val changes = MutableSharedFlow<Unit>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )

        fun notifyRequestsChanged() {
            changes.tryEmit(Unit)
        }

        val MOCK_DEMO_MEDIA_RESULTS = listOf(
            MediaResult(
                id = 4,
                mediaType = "movie",
                title = "Dune: Part Two",
                overview = "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
                posterPath = "/1pdfLPoLaaBqGUEM1abOYvwM1Wc.jpg",
                backdropPath = "/xOMo8ScSuZcu2v82ZAZFLq2e74y.jpg",
                releaseDate = "2024-03-01",
                voteAverage = 8.5,
                mediaInfo = MediaInfo(id = 4, tmdbId = 4, status = 1)
            ),
            MediaResult(
                id = 1,
                mediaType = "movie",
                title = "Oppenheimer",
                overview = "The story of J. Robert Oppenheimer's role in the development of the atomic bomb during World War II.",
                posterPath = "/ptpr0kGA5kUQydAOmwacGjYyIPP.jpg",
                backdropPath = "/fm6KqXrm23Z92GvWwKW9L9zY4L.jpg",
                releaseDate = "2023-07-19",
                voteAverage = 8.1,
                mediaInfo = MediaInfo(id = 1, tmdbId = 1, status = 4)
            ),
            MediaResult(
                id = 5,
                mediaType = "movie",
                title = "Barbie",
                overview = "Barbie and Ken are having the time of their lives in the colorful and seemingly perfect world of Barbie Land.",
                posterPath = "/iuFNMS8U5cb6xfzi51utWStHKOT.jpg",
                backdropPath = "/ctMserH8g2dyotyaVPbW8YgWwio.jpg",
                releaseDate = "2023-07-19",
                voteAverage = 7.1,
                mediaInfo = MediaInfo(id = 5, tmdbId = 5, status = 1)
            ),
            MediaResult(
                id = 2,
                mediaType = "tv",
                name = "The Last of Us",
                overview = "Twenty years after modern civilization has been destroyed, Joel is hired to smuggle Ellie out of an oppressive quarantine zone.",
                posterPath = "/u3bZgnGQ9T01sWNhyveQz0wH0Hl.jpg",
                backdropPath = "/uDGy1KG8ydHKgrBK9gL2GZ2iWUt.jpg",
                firstAirDate = "2023-01-15",
                voteAverage = 8.6,
                mediaInfo = MediaInfo(id = 2, tmdbId = 2, status = 1)
            ),
            MediaResult(
                id = 6,
                mediaType = "tv",
                name = "The Bear",
                overview = "A young chef from the fine dining world returns to Chicago to run his family's sandwich shop.",
                posterPath = "/s6d5NveP0x9bB5kY8v3J3k3.jpg",
                backdropPath = "/mHz4gW1tY9c.jpg",
                firstAirDate = "2022-06-23",
                voteAverage = 8.6,
                mediaInfo = MediaInfo(id = 6, tmdbId = 6, status = 4)
            )
        )
    }

    override val serverConfig: Flow<ServerConfig>
        get() = userPreferencesRepository.serverConfigFlow

    override val requestChanges: Flow<Unit> = changes

    override val isPushRegistered: Flow<Boolean>
        get() = userPreferencesRepository.isPushRegisteredFlow

    override suspend fun getServerConfigOnce(): ServerConfig {
        return userPreferencesRepository.getServerConfigOnce()
    }

    override suspend fun saveServerConfig(serverUrl: String, apiKey: String, plexToken: String?) {
        userPreferencesRepository.saveServerConfig(serverUrl, apiKey, plexToken)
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
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun createPlexPin(): Result<PlexPinResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val response = plexApiService.createPin()
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(Exception("Failed to create Plex PIN: HTTP ${response.code()} - ${response.message()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun checkPlexPin(pinId: Long): Result<PlexPinResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val response = plexApiService.checkPin(pinId)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(Exception("Failed to check Plex PIN: HTTP ${response.code()} - ${response.message()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun findSeerrServer(authToken: String): String? = withContext(Dispatchers.IO) {
        val hosts = try {
            plexApiService.getResources(authToken).body().orEmpty().localServerHosts()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        hosts
            .map { host -> async { "http://$host:$SEERR_DEFAULT_PORT".takeIf { isSeerr(it) } } }
            .awaitAll()
            .firstNotNullOfOrNull { it }
    }

    private suspend fun isSeerr(url: String): Boolean = try {
        val status = withTimeoutOrNull(SERVER_PROBE_TIMEOUT) {
            RetrofitClient.createTestApiService(url).getStatus().body()
        }
        status?.version != null && status.commitTag != null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    override suspend fun authenticateWithPlex(serverUrl: String, authToken: String): Result<User> {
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
                        userPreferencesRepository.savePlexSession(serverUrl, authToken, sessionCookie)
                        Result.success(user)
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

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
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun getServerSettings(): Result<PublicSettings> = apiCall { apiService.getPublicSettings() }

    override suspend fun registerPushSubscription(subscription: PushSubscription): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                // The server answers without a body
                val response = apiService.registerPushSubscription(subscription)
                if (response.isSuccessful) Result.success(Unit) else Result.failure(httpError(response))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun getCurrentUser(): Result<User> {
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getAuthMe()
                val user = response.body()
                if (response.isSuccessful && user != null) {
                    Result.success(user)
                } else {
                    Result.failure(httpError(response))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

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

    override suspend fun declineRequest(requestId: Int): Result<MediaRequest> =
        apiCall { apiService.declineRequest(requestId) }
            .onSuccess { onDecided(requestId, RequestProgress.DECLINED) }

    private suspend fun onDecided(requestId: Int, progress: RequestProgress) {
        // Nobody needs a notification about their own decision
        userPreferencesRepository.saveRequestProgress(requestId, progress)
        notifyRequestsChanged()
    }

    override suspend fun getTrending(page: Int): Result<MediaSearchResponse> {
        val config = userPreferencesRepository.getServerConfigOnce()
        if (!config.isValid) {
            return Result.success(MediaSearchResponse(page = page, totalPages = 1, totalResults = MOCK_DEMO_MEDIA_RESULTS.size, results = MOCK_DEMO_MEDIA_RESULTS))
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getTrending(page)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(httpError(response))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getDiscoverMovies(page: Int): Result<MediaSearchResponse> {
        val config = userPreferencesRepository.getServerConfigOnce()
        val mockMovies = MOCK_DEMO_MEDIA_RESULTS.filter { it.effectiveMediaType == "movie" }
        if (!config.isValid) {
            return Result.success(MediaSearchResponse(page = page, totalPages = 1, totalResults = mockMovies.size, results = mockMovies))
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getDiscoverMovies(page)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(httpError(response))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getDiscoverTv(page: Int): Result<MediaSearchResponse> {
        val config = userPreferencesRepository.getServerConfigOnce()
        val mockTv = MOCK_DEMO_MEDIA_RESULTS.filter { it.effectiveMediaType == "tv" }
        if (!config.isValid) {
            return Result.success(MediaSearchResponse(page = page, totalPages = 1, totalResults = mockTv.size, results = mockTv))
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getDiscoverTv(page)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(httpError(response))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun searchMedia(query: String, page: Int): Result<MediaSearchResponse> {
        val config = userPreferencesRepository.getServerConfigOnce()
        val filteredMock = MOCK_DEMO_MEDIA_RESULTS.filter {
            it.displayTitle.contains(query, ignoreCase = true) || (it.overview?.contains(query, ignoreCase = true) == true)
        }
        if (!config.isValid) {
            return Result.success(MediaSearchResponse(page = page, totalPages = 1, totalResults = filteredMock.size, results = filteredMock))
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.searchMedia(query, page)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(httpError(response))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getMovieDetails(id: Int): Result<MediaDetails> {
        val config = userPreferencesRepository.getServerConfigOnce()
        val mockMatch = MOCK_DEMO_MEDIA_RESULTS.find { it.id == id && it.effectiveMediaType == "movie" }
        val mockDetails = MediaDetails(
            id = id,
            title = mockMatch?.title ?: "Dune: Part Two",
            overview = mockMatch?.overview ?: "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
            posterPath = mockMatch?.posterPath ?: "/1pdfLPoLaaBqGUEM1abOYvwM1Wc.jpg",
            backdropPath = mockMatch?.backdropPath ?: "/xOMo8ScSuZcu2v82ZAZFLq2e74y.jpg",
            releaseDate = mockMatch?.releaseDate ?: "2024-03-01",
            runtime = 166,
            voteAverage = mockMatch?.voteAverage ?: 8.5,
            voteCount = 4200,
            genres = listOf(Genre(id = 1, name = "Sci-Fi"), Genre(id = 2, name = "Adventure")),
            credits = Credits(
                cast = listOf(
                    Cast(id = 1, name = "Timothée Chalamet", character = "Paul Atreides"),
                    Cast(id = 2, name = "Zendaya", character = "Chani"),
                    Cast(id = 3, name = "Rebecca Ferguson", character = "Lady Jessica"),
                    Cast(id = 4, name = "Javier Bardem", character = "Stilgar")
                )
            ),
            mediaInfo = mockMatch?.mediaInfo
        )

        if (!config.isValid) {
            return Result.success(mockDetails)
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getMovieDetails(id)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(httpError(response))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getTvDetails(id: Int): Result<MediaDetails> {
        val config = userPreferencesRepository.getServerConfigOnce()
        val mockMatch = MOCK_DEMO_MEDIA_RESULTS.find { it.id == id && it.effectiveMediaType == "tv" }
        val mockDetails = MediaDetails(
            id = id,
            name = mockMatch?.name ?: "The Last of Us",
            overview = mockMatch?.overview ?: "Twenty years after modern civilization has been destroyed, Joel is hired to smuggle Ellie out of an oppressive quarantine zone.",
            posterPath = mockMatch?.posterPath ?: "/u3bZgnGQ9T01sWNhyveQz0wH0Hl.jpg",
            backdropPath = mockMatch?.backdropPath ?: "/uDGy1KG8ydHKgrBK9gL2GZ2iWUt.jpg",
            firstAirDate = mockMatch?.firstAirDate ?: "2023-01-15",
            numberOfSeasons = 2,
            numberOfEpisodes = 16,
            seasons = listOf(
                Season(id = 1, seasonNumber = 1, name = "Season 1", episodeCount = 9),
                Season(id = 2, seasonNumber = 2, name = "Season 2", episodeCount = 7)
            ),
            voteAverage = mockMatch?.voteAverage ?: 8.6,
            genres = listOf(Genre(id = 1, name = "Drama"), Genre(id = 2, name = "Sci-Fi & Fantasy")),
            credits = Credits(
                cast = listOf(
                    Cast(id = 10, name = "Pedro Pascal", character = "Joel Miller"),
                    Cast(id = 11, name = "Bella Ramsey", character = "Ellie Williams")
                )
            ),
            mediaInfo = mockMatch?.mediaInfo
        )

        if (!config.isValid) {
            return Result.success(mockDetails)
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.getTvDetails(id)
                if (response.isSuccessful && response.body() != null) {
                    Result.success(response.body()!!)
                } else {
                    Result.failure(httpError(response))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun createRequest(request: MediaRequestCreateRequest): Result<MediaRequestCreateResponse> {
        val config = userPreferencesRepository.getServerConfigOnce()
        val mockResponse = MediaRequestCreateResponse(
            id = (200..999).random(),
            status = 1,
            type = request.mediaType,
            media = MediaInfo(
                id = request.mediaId,
                tmdbId = request.mediaId,
                status = 1
            ),
            requestedBy = User(id = 1, username = "Current User")
        )

        if (!config.isValid) {
            return Result.success(mockResponse)
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.createRequest(request)
                val created = response.body()
                when {
                    !response.isSuccessful || created == null -> Result.failure(httpError(response))
                    // Seerr answers 202 with only a message when there was nothing left to request
                    created.id == null -> Result.failure(Exception(created.message ?: "Nothing was requested"))
                    else -> {
                        notifyRequestsChanged()
                        Result.success(created)
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
}

/** The body Seerr sends along with an error status. */
@JsonClass(generateAdapter = true)
internal data class ServerError(
    @param:Json(name = "message") val message: String? = null
)
