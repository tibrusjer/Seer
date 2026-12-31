package com.limadd.seerr.data.repository

import com.limadd.seerr.data.local.NewServer
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.local.WidgetSnapshot
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.PushSubscription
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.model.localServerHosts
import com.limadd.seerr.data.remote.ActiveServerUrlCache
import com.limadd.seerr.data.remote.PlexApiService
import com.limadd.seerr.data.remote.RetrofitClient
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.Response
import java.io.EOFException
import kotlin.time.Duration.Companion.seconds

/**
 * The repository the app uses. It finds out whether a server is Seerr or Ombi when connecting, and
 * passes everything on to the one for the connected server.
 */
class ServerRepository(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val seerr: SeerrRepository = SeerrRepositoryImpl(userPreferencesRepository),
    private val ombi: SeerrRepository = OmbiRepository(userPreferencesRepository, seerr),
    private val plexApiService: PlexApiService = RetrofitClient.createPlexApiService(),
    private val probeServer: (suspend (String) -> ServerType?)? = null
) : SeerrRepository by seerr {

    private fun of(type: ServerType): SeerrRepository = when (type) {
        ServerType.SEERR -> seerr
        ServerType.OMBI -> ombi
    }

    override suspend fun getServerConfigOnce() = userPreferencesRepository.getServerConfigOnce()

    private suspend fun connected() = of(getServerConfigOnce().serverType)

    /** Runs [connect] on the repository for the server at [serverUrl]. */
    private suspend fun connectTo(
        serverUrl: String,
        connect: suspend SeerrRepository.() -> Result<User>
    ): Result<User> = try {
        val type = resolveServerType(serverUrl)
        if (type == null) {
            Result.failure(Exception("No Seerr or Ombi server answers at this address. Check the address and the port."))
        } else {
            of(type).connect()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun resolveServerType(serverUrl: String): ServerType? =
        if (probeServer != null) probeServer.invoke(serverUrl) else detectServer(serverUrl)

    /** Null when something else answers. Throws when nothing does. */
    private suspend fun detectServer(serverUrl: String): ServerType? = withContext(Dispatchers.IO) {
        when {
            probe { RetrofitClient.createTestApiService(serverUrl).getStatus() }?.version != null -> ServerType.SEERR
            // Seerr doesn't know this address, and other servers don't answer it with a version
            probe { RetrofitClient.createOmbiTestService(serverUrl).getVersion() }
                ?.let { OMBI_VERSION.matches(it) } == true -> ServerType.OMBI
            else -> null
        }
    }

    private suspend fun <T> probe(call: suspend () -> Response<T>): T? = try {
        call().body()
    } catch (_: JsonDataException) {
        null
    } catch (_: JsonEncodingException) {
        null
    } catch (_: EOFException) {
        null
    }

    override suspend fun findServer(authToken: String): String? = withContext(Dispatchers.IO) {
        val hosts = try {
            val clientId = userPreferencesRepository.getOrCreatePlexClientId()
            plexApiService.getResources(authToken, clientIdentifier = clientId).body().orEmpty().localServerHosts()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        DEFAULT_PORTS
            .flatMap { port -> hosts.map { host -> "http://$host:$port" } }
            .map { url -> async { url.takeIf { answers(it) } } }
            .awaitAll()
            .firstNotNullOfOrNull { it }
    }

    private suspend fun answers(url: String): Boolean = try {
        withTimeoutOrNull(SERVER_PROBE_TIMEOUT) { resolveServerType(url) } != null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    override suspend fun saveServerConfig(
        serverUrl: String,
        apiKey: String,
        plexToken: String?,
        fallbackUrl: String,
        profileName: String,
        asNewProfile: Boolean
    ) {
        val type = try {
            resolveServerType(serverUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        ActiveServerUrlCache.clear()
        userPreferencesRepository.saveServerConfig(
            serverUrl = serverUrl,
            apiKey = apiKey,
            plexToken = plexToken,
            serverType = type ?: getServerConfigOnce().serverType,
            fallbackUrl = fallbackUrl,
            profileName = profileName,
            asNewProfile = asNewProfile
        )
    }

    override suspend fun saveFallbackUrl(fallbackUrl: String) {
        ActiveServerUrlCache.clear()
        userPreferencesRepository.saveFallbackUrl(fallbackUrl)
    }

    override suspend fun switchProfile(profileId: String) {
        ActiveServerUrlCache.clear()
        userPreferencesRepository.switchProfile(profileId)
    }

    override suspend fun deleteProfile(profileId: String) {
        ActiveServerUrlCache.clear()
        userPreferencesRepository.deleteProfile(profileId)
    }

    override suspend fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        userPreferencesRepository.saveWidgetSnapshot(snapshot)
    }

    override suspend fun testConnection(serverUrl: String, apiKey: String, plexToken: String?): Result<User> =
        if (apiKey.isBlank() && plexToken.isNullOrBlank()) {
            // Signed in with a password, which the app doesn't keep
            getCurrentUser()
        } else {
            connectTo(serverUrl) { testConnection(serverUrl, apiKey, plexToken) }
        }

    override suspend fun authenticateWithPlex(serverUrl: String, authToken: String, newServer: NewServer?) =
        connectTo(serverUrl) { authenticateWithPlex(serverUrl, authToken, newServer) }

    override suspend fun signInWithPassword(
        serverUrl: String,
        userName: String,
        password: String,
        newServer: NewServer?
    ) = connectTo(serverUrl) { signInWithPassword(serverUrl, userName, password, newServer) }

    override suspend fun getCurrentUser() = connected().getCurrentUser()

    override suspend fun getServerSettings() = connected().getServerSettings()

    override suspend fun registerPushSubscription(subscription: PushSubscription) =
        connected().registerPushSubscription(subscription)

    override suspend fun getAllRequests(take: Int, skip: Int, filter: String?, requestedBy: Int?) =
        connected().getAllRequests(take, skip, filter, requestedBy)

    override suspend fun getRequestCount() = connected().getRequestCount()

    override suspend fun getRequestById(requestId: Int) = connected().getRequestById(requestId)

    override suspend fun approveRequest(requestId: Int) = connected().approveRequest(requestId)

    override suspend fun declineRequest(requestId: Int, reason: String?) = connected().declineRequest(requestId, reason)

    override suspend fun deleteRequest(requestId: Int) = connected().deleteRequest(requestId)

    override suspend fun getTrending(page: Int) = connected().getTrending(page)

    override suspend fun getDiscoverMovies(page: Int) = connected().getDiscoverMovies(page)

    override suspend fun getUpcomingMovies(page: Int) = connected().getUpcomingMovies(page)

    override suspend fun getDiscoverTv(page: Int) = connected().getDiscoverTv(page)

    override suspend fun getGenres(mediaType: String) = connected().getGenres(mediaType)

    override suspend fun discoverByGenre(mediaType: String, genreId: Int, page: Int) =
        connected().discoverByGenre(mediaType, genreId, page)

    override suspend fun searchMedia(query: String, page: Int) = connected().searchMedia(query, page)

    override suspend fun getMovieDetails(id: Int) = connected().getMovieDetails(id)

    override suspend fun getTvDetails(id: Int) = connected().getTvDetails(id)

    override suspend fun getRecommendations(mediaId: Int, mediaType: String) =
        connected().getRecommendations(mediaId, mediaType)

    override suspend fun getPersonCredits(personId: Int) = connected().getPersonCredits(personId)

    override suspend fun getServiceServers(mediaType: String, is4k: Boolean) =
        connected().getServiceServers(mediaType, is4k)

    override suspend fun reportIssue(mediaInfoId: Int, issueType: Int, message: String) =
        connected().reportIssue(mediaInfoId, issueType, message)

    override suspend fun createRequest(request: MediaRequestCreateRequest) = connected().createRequest(request)

    private companion object {
        /** Seerr, then Ombi in Docker, then Ombi installed directly. */
        val DEFAULT_PORTS = listOf(5055, 3579, 5000)
        val SERVER_PROBE_TIMEOUT = 5.seconds
        val OMBI_VERSION = Regex("""\d+\.\d+.*""")
    }
}
