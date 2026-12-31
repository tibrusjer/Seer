package com.limadd.seerr.data.repository

import com.limadd.seerr.data.local.NewServer
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.PushSubscription
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.model.ServiceServerDetails
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.remote.RetrofitClient
import com.limadd.seerr.data.remote.ombi.OmbiApiService
import com.limadd.seerr.data.remote.ombi.OmbiDecision
import com.limadd.seerr.data.remote.ombi.OmbiLogin
import com.limadd.seerr.data.remote.ombi.OmbiNewMovieRequest
import com.limadd.seerr.data.remote.ombi.OmbiPage
import com.limadd.seerr.data.remote.ombi.OmbiPlexLogin
import com.limadd.seerr.data.remote.ombi.OmbiResult
import com.limadd.seerr.data.remote.ombi.OmbiToken
import com.limadd.seerr.data.remote.ombi.OmbiUser
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import retrofit2.Response

/** Talks to Ombi. [common] does what isn't specific to a server, such as Plex codes and stored settings. */
class OmbiRepository(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val common: SeerrRepository,
    private val api: OmbiApiService = RetrofitClient.createOmbiService(userPreferencesRepository)
) : SeerrRepository by common {

    // Connecting

    override suspend fun testConnection(serverUrl: String, apiKey: String, plexToken: String?): Result<User> = call {
        if (apiKey.isNotBlank()) {
            RetrofitClient.createOmbiTestService(serverUrl, apiKey = apiKey).getCurrentUser()
                .bodyOrThrow("Ombi didn't accept the API key.").toApiKeyUser()
        } else {
            signInWithPlex(serverUrl, plexToken.orEmpty()).second
        }
    }

    override suspend fun authenticateWithPlex(
        serverUrl: String,
        authToken: String,
        newServer: NewServer?
    ): Result<User> = call {
        val (token, user) = signInWithPlex(serverUrl, authToken)
        userPreferencesRepository.savePlexSession(serverUrl, authToken, token, ServerType.OMBI, newServer)
        user
    }

    private suspend fun signInWithPlex(serverUrl: String, plexToken: String): Pair<String, User> =
        RetrofitClient.createOmbiTestService(serverUrl)
            .signInWithPlex(OmbiPlexLogin(plexToken))
            .toSession(serverUrl, "Your Plex account isn't a user in Ombi yet. Ask the owner to import Plex users.")

    override suspend fun signInWithPassword(
        serverUrl: String,
        userName: String,
        password: String,
        newServer: NewServer?
    ): Result<User> = call {
        val (token, user) = RetrofitClient.createOmbiTestService(serverUrl)
            .signIn(OmbiLogin(userName.trim(), password))
            .toSession(serverUrl, "Wrong username or password.")
        userPreferencesRepository.savePasswordSession(serverUrl, userName, token, newServer)
        user
    }

    private suspend fun Response<OmbiToken>.toSession(serverUrl: String, deniedMessage: String): Pair<String, User> {
        val token = bodyOrThrow(deniedMessage).accessToken ?: throw Exception(deniedMessage)
        val user = RetrofitClient.createOmbiTestService(serverUrl, token = token).getCurrentUser().bodyOrThrow()
        return token to user.toUser()
    }

    override suspend fun getCurrentUser(): Result<User> = call {
        val user = api.getCurrentUser().bodyOrThrow()
        if (userPreferencesRepository.getServerConfigOnce().apiKey.isNotBlank()) user.toApiKeyUser() else user.toUser()
    }

    /** Ombi lets an API key do everything, but doesn't list any roles for it. */
    private fun OmbiUser.toApiKeyUser() = toUser().copy(username = "API key", permissions = User.ADMIN)

    override suspend fun getServerSettings(): Result<PublicSettings> = call {
        val features = api.getFeatures().bodyOrThrow()
        PublicSettings(movie4kEnabled = features.any { it.name == "Movie4KRequests" && it.enabled == true })
    }

    override suspend fun registerPushSubscription(subscription: PushSubscription): Result<Unit> =
        Result.failure(UnsupportedOperationException("Ombi can't send push messages to this app"))

    // Browsing

    override suspend fun getTrending(page: Int): Result<MediaSearchResponse> {
        if (!userPreferencesRepository.getServerConfigOnce().isValid) return Result.success(MediaSearchResponse(page = page))
        return call {
            coroutineScope {
                val count = PAGE_SIZE / 2
                val movies = async { api.getMovies("nowplaying", (page - 1) * count, count).bodyOrThrow() }
                val shows = async { api.getShows("trending", (page - 1) * count, count).bodyOrThrow() }
                val movieResults = movies.await().map { it.toMediaResult() }
                val showResults = shows.await().map { it.toMediaResult() }
                // Take turns, since Ombi has no list with both
                val mixed = (0 until maxOf(movieResults.size, showResults.size))
                    .flatMap { listOfNotNull(movieResults.getOrNull(it), showResults.getOrNull(it)) }
                mixed.toPage(page)
            }
        }
    }

    override suspend fun getDiscoverMovies(page: Int): Result<MediaSearchResponse> {
        if (!userPreferencesRepository.getServerConfigOnce().isValid) return Result.success(MediaSearchResponse(page = page))
        return call {
            api.getMovies("popular", (page - 1) * PAGE_SIZE, PAGE_SIZE).bodyOrThrow().map { it.toMediaResult() }.toPage(page)
        }
    }

    override suspend fun getUpcomingMovies(page: Int): Result<MediaSearchResponse> {
        if (!userPreferencesRepository.getServerConfigOnce().isValid) return Result.success(MediaSearchResponse(page = page))
        return call {
            api.getMovies("upcoming", (page - 1) * PAGE_SIZE, PAGE_SIZE).bodyOrThrow().map { it.toMediaResult() }.toPage(page)
        }
    }

    override suspend fun getDiscoverTv(page: Int): Result<MediaSearchResponse> {
        if (!userPreferencesRepository.getServerConfigOnce().isValid) return Result.success(MediaSearchResponse(page = page))
        return call {
            api.getShows("popular", (page - 1) * PAGE_SIZE, PAGE_SIZE).bodyOrThrow().map { it.toMediaResult() }.toPage(page)
        }
    }

    override suspend fun getGenres(mediaType: String): Result<List<Genre>> = Result.success(emptyList())

    override suspend fun discoverByGenre(mediaType: String, genreId: Int, page: Int): Result<MediaSearchResponse> =
        Result.success(MediaSearchResponse(page = page))

    override suspend fun getRecommendations(mediaId: Int, mediaType: String): Result<List<MediaResult>> =
        Result.success(emptyList())

    override suspend fun getPersonCredits(personId: Int): Result<List<MediaResult>> =
        Result.success(emptyList())

    override suspend fun getServiceServers(mediaType: String, is4k: Boolean): Result<List<ServiceServerDetails>> =
        Result.success(emptyList())

    override suspend fun reportIssue(mediaInfoId: Int, issueType: Int, message: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Ombi doesn't support reporting media issues from this app."))

    private fun List<MediaResult>.toPage(page: Int) = MediaSearchResponse(
        page = page,
        totalPages = if (isEmpty()) page else page + 1,
        totalResults = size,
        results = this
    )

    /** Ombi's search doesn't say what is requested or available, so each title is looked up as well. */
    override suspend fun searchMedia(query: String, page: Int): Result<MediaSearchResponse> {
        if (!userPreferencesRepository.getServerConfigOnce().isValid) return Result.success(MediaSearchResponse(page = page))
        return call {
            if (page > 1) return@call MediaSearchResponse(page = page, totalPages = 1)
            val found = api.search(query.trim()).bodyOrThrow().mapNotNull { it.toMediaResult() }.take(PAGE_SIZE)
            val lookups = Semaphore(PARALLEL_LOOKUPS)
            val results = coroutineScope {
                found.map { result -> async { lookups.withPermit { lookUp(result) } } }.awaitAll()
            }
            MediaSearchResponse(page = 1, totalPages = 1, totalResults = results.size, results = results)
        }
    }

    private suspend fun lookUp(result: MediaResult): MediaResult {
        val id = result.id ?: return result
        return try {
            if (result.mediaType == "tv") {
                api.getShow(id).body()?.toMediaResult()
            } else {
                api.getMovie(id).body()?.toMediaResult()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }?.copy(id = id) ?: result
    }

    override suspend fun getMovieDetails(id: Int): Result<MediaDetails> =
        call { api.getMovie(id).bodyOrThrow().toMediaDetails() }

    override suspend fun getTvDetails(id: Int): Result<MediaDetails> =
        call { api.getShow(id).bodyOrThrow().toMediaDetails() }

    // Requests

    override suspend fun getAllRequests(
        take: Int,
        skip: Int,
        filter: String?,
        requestedBy: Int?
    ): Result<List<MediaRequest>> {
        if (!userPreferencesRepository.getServerConfigOnce().isValid) return Result.success(emptyList())
        return call {
            val needed = skip + take
            fun isWanted(request: MediaRequest) =
                request.matches(filter) && (requestedBy == null || request.requestedBy?.id == requestedBy)

            coroutineScope {
                val status = when {
                    filter == "declined" -> "denied"
                    filter in STATUS_LISTS -> filter
                    else -> null
                }
                val movies = async {
                    collect(needed, { row -> row.toMediaRequests().any(::isWanted) }) { count, position ->
                        if (status == null) {
                            api.getMovieRequests(count, position, "requestedDate")
                        } else {
                            api.getMovieRequestsByStatus(status, count, position)
                        }.bodyOrThrow()
                    }.flatMap { it.toMediaRequests() }
                }
                // The lists above sort by the date of the normal request and leave 4K ones out or at the end
                val movies4k = async {
                    collect(
                        needed,
                        { row -> row.toMediaRequests().any { it.is4k == true && isWanted(it) } }
                    ) { count, position ->
                        api.getMovieRequests(count, position, "requestedDate4k").bodyOrThrow()
                    }.flatMap { it.toMediaRequests() }.filter { it.is4k == true }
                }
                val shows = async { loadShowRequests(needed, status, ::isWanted) }

                (movies.await() + movies4k.await() + shows.await())
                    .filter(::isWanted)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt.orEmpty() }
                    .drop(skip)
                    .take(take)
            }
        }
    }

    /**
     * Ombi's lists only have the newest request for each show, although several can wait for approval.
     * So they tell which shows to look at, and the requests are then read show by show.
     */
    private suspend fun loadShowRequests(
        needed: Int,
        status: String?,
        isWanted: (MediaRequest) -> Boolean
    ): List<MediaRequest> = coroutineScope {
        // The list for all statuses leaves out even more
        val newest = (if (status == null) STATUS_LISTS else listOf(status)).map { list ->
            async {
                collect(needed, { row -> isWanted(row.toMediaRequest()) }) { count, position ->
                    api.getShowRequestsByStatus(list, count, position).bodyOrThrow()
                }
            }
        }.awaitAll().flatten()

        val lookups = Semaphore(PARALLEL_LOOKUPS)
        newest.sortedByDescending { it.requestedDate.orEmpty() }
            .mapNotNull { it.showId }
            .distinct()
            .take(needed)
            .map { showId -> async { lookups.withPermit { api.getRequestsForShow(showId).bodyOrThrow() } } }
            .awaitAll()
            .flatten()
            .map { it.toMediaRequest() }
    }

    /** Reads pages until there are [needed] wanted rows. Ombi can't filter by user itself. */
    private suspend fun <T> collect(
        needed: Int,
        isWanted: (T) -> Boolean,
        loadPage: suspend (count: Int, position: Int) -> OmbiPage<T>
    ): List<T> {
        val found = mutableListOf<T>()
        val count = needed.coerceAtMost(MAX_PAGE)
        var position = 0
        do {
            val rows = loadPage(count, position).collection.orEmpty()
            found += rows.filter(isWanted)
            position += count
        } while (found.size < needed && rows.size == count && position < MAX_SCANNED)
        return found
    }
    override suspend fun getRequestCount(): Result<RequestCountResponse> {
        if (!userPreferencesRepository.getServerConfigOnce().isValid) return Result.success(RequestCountResponse(pending = 0))
        return call {
            val count = api.getRequestCount().bodyOrThrow()
            RequestCountResponse(
                total = listOfNotNull(count.pending, count.approved, count.available, count.denied).sum(),
                pending = count.pending ?: 0,
                approved = count.approved ?: 0,
                processing = count.approved ?: 0,
                available = count.available ?: 0,
                declined = count.denied ?: 0
            )
        }
    }

    override suspend fun getRequestById(requestId: Int): Result<MediaRequest> = call { findRequest(requestId) }

    private suspend fun findRequest(requestId: Int): MediaRequest {
        val ombiId = OmbiRequestId.fromAppId(requestId) ?: throw Exception(REQUEST_GONE)
        val requests = if (ombiId.kind == OmbiRequestId.Kind.SHOW) {
            findShowRequests(ombiId.id)
        } else {
            val response = api.getMovieRequest(ombiId.id)
            // Ombi fails when the request was deleted
            if (response.code() >= 500) emptyList() else response.bodyOrThrow(emptyMessage = REQUEST_GONE).toMediaRequests()
        }
        return requests.find { it.id == requestId } ?: throw Exception(REQUEST_GONE)
    }

    /** Checks the first page of each status list before falling back to downloading all requested shows. */
    private suspend fun findShowRequests(childRequestId: Int): List<MediaRequest> {
        val recentMatch = coroutineScope {
            STATUS_LISTS.map { status ->
                async {
                    api.getShowRequestsByStatus(status, PAGE_SIZE, 0).body()?.collection.orEmpty()
                        .firstOrNull { it.id == childRequestId }
                        ?.let { it.showId ?: it.show?.id }
                }
            }.awaitAll().firstNotNullOfOrNull { it }
        }
        if (recentMatch != null) {
            val fromRecent = api.getRequestsForShow(recentMatch).bodyOrThrow().map { it.toMediaRequest() }
            if (fromRecent.any { OmbiRequestId.fromAppId(it.id)?.id == childRequestId }) return fromRecent
        }

        // Ombi can't look up a single show request directly when it isn't on the first page
        val show = api.getAllRequestedShows().bodyOrThrow()
            .find { show -> show.requests.orEmpty().any { it.id == childRequestId } }
        return show?.id?.let { api.getRequestsForShow(it).bodyOrThrow() }.orEmpty().map { it.toMediaRequest() }
    }
    override suspend fun approveRequest(requestId: Int): Result<MediaRequest> = decide(
        requestId, RequestStatus.APPROVED, RequestProgress.APPROVED, null, api::approveMovie, api::approveShow
    )

    override suspend fun declineRequest(requestId: Int, reason: String?): Result<MediaRequest> = decide(
        requestId, RequestStatus.DECLINED, RequestProgress.DECLINED, reason, api::denyMovie, api::denyShow
    )

    override suspend fun deleteRequest(requestId: Int): Result<Unit> = call {
        val ombiId = OmbiRequestId.fromAppId(requestId) ?: throw Exception(REQUEST_GONE)
        val response = if (ombiId.kind == OmbiRequestId.Kind.SHOW) {
            api.deleteShowRequest(ombiId.id)
        } else {
            api.deleteMovieRequest(ombiId.id)
        }
        if (!response.isSuccessful) {
            when (response.code()) {
                401 -> throw Exception("Ombi no longer accepts your sign-in. Sign out and in again.")
                403 -> throw Exception("Your Ombi account isn't allowed to do this.")
                else -> throw Exception("Ombi server error: HTTP ${response.code()}")
            }
        }
    }.onSuccess { SeerrRepositoryImpl.notifyRequestsChanged() }

    private suspend fun decide(
        requestId: Int,
        status: RequestStatus,
        progress: RequestProgress,
        reason: String?,
        sendForMovie: suspend (OmbiDecision) -> Response<OmbiResult>,
        sendForShow: suspend (OmbiDecision) -> Response<OmbiResult>
    ): Result<MediaRequest> = call {
        val ombiId = OmbiRequestId.fromAppId(requestId) ?: throw Exception(REQUEST_GONE)
        val decision = OmbiDecision(
            id = ombiId.id,
            is4k = ombiId.kind == OmbiRequestId.Kind.MOVIE_4K,
            reason = reason.orEmpty()
        )
        val send = if (ombiId.kind == OmbiRequestId.Kind.SHOW) sendForShow else sendForMovie
        send(decision).resultOrThrow()
        MediaRequest(id = requestId, status = status.code)
    }.onSuccess {
        // Nobody needs a notification about their own decision
        userPreferencesRepository.saveRequestProgress(requestId, progress)
        SeerrRepositoryImpl.notifyRequestsChanged()
    }

    override suspend fun createRequest(request: MediaRequestCreateRequest): Result<MediaRequestCreateResponse> = call {
        val is4k = request.is4k == true
        val (result, kind) = if (request.mediaType == "tv") {
            val show = api.getShow(request.mediaId).bodyOrThrow()
            api.requestShow(show.toNewRequest(request.mediaId, request.seasons)) to OmbiRequestId.Kind.SHOW
        } else {
            api.requestMovie(OmbiNewMovieRequest(request.mediaId, is4k)) to
                if (is4k) OmbiRequestId.Kind.MOVIE_4K else OmbiRequestId.Kind.MOVIE
        }
        val ombiId = result.resultOrThrow().requestId ?: 0
        val isApproved = getServerConfigOnce().apiKey.isNotBlank() ||
            api.getCurrentUser().body()?.isAutoApproved(kind) == true
        MediaRequestCreateResponse(
            id = OmbiRequestId(ombiId, kind).appId,
            status = (if (isApproved) RequestStatus.APPROVED else RequestStatus.PENDING).code,
            type = request.mediaType
        )
    }.onSuccess { SeerrRepositoryImpl.notifyRequestsChanged() }

    // Errors

    private suspend fun <T> call(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                if (e is JsonDataException || e is JsonEncodingException) {
                    Exception("Ombi gave an answer the app doesn't understand. Ombi 4 or newer is needed.", e)
                } else {
                    e
                }
            )
        }
    }

    private fun <T : Any> Response<T>.bodyOrThrow(
        deniedMessage: String = "Ombi no longer accepts your sign-in. Sign out and in again.",
        emptyMessage: String = "Ombi gave an empty answer."
    ): T = when {
        code() == 401 -> throw Exception(deniedMessage)
        code() == 403 -> throw Exception("Your Ombi account isn't allowed to do this.")
        !isSuccessful -> throw Exception("Ombi server error: HTTP ${code()}")
        else -> body() ?: throw Exception(emptyMessage)
    }

    private fun Response<OmbiResult>.resultOrThrow(): OmbiResult = bodyOrThrow().also {
        if (it.result != true || it.isError == true) {
            throw Exception(
                it.errorMessage?.takeIf(String::isNotBlank)
                    ?: it.message?.takeIf(String::isNotBlank)
                    ?: "Ombi didn't accept this"
            )
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
        const val MAX_PAGE = 100

        /** Stops the search for someone's requests on servers with a long history. */
        const val MAX_SCANNED = 500
        const val PARALLEL_LOOKUPS = 6
        const val REQUEST_GONE = "This request no longer exists"
        val STATUS_LISTS = listOf("pending", "processing", "available", "denied")
    }
}
