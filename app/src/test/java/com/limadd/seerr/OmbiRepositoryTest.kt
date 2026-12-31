package com.limadd.seerr

import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.remote.ombi.OmbiApiService
import com.limadd.seerr.data.remote.ombi.OmbiClaim
import com.limadd.seerr.data.remote.ombi.OmbiDecision
import com.limadd.seerr.data.remote.ombi.OmbiFeature
import com.limadd.seerr.data.remote.ombi.OmbiLogin
import com.limadd.seerr.data.remote.ombi.OmbiMovie
import com.limadd.seerr.data.remote.ombi.OmbiMovieRequest
import com.limadd.seerr.data.remote.ombi.OmbiNewMovieRequest
import com.limadd.seerr.data.remote.ombi.OmbiNewShowRequest
import com.limadd.seerr.data.remote.ombi.OmbiPage
import com.limadd.seerr.data.remote.ombi.OmbiPlexLogin
import com.limadd.seerr.data.remote.ombi.OmbiRequestCount
import com.limadd.seerr.data.remote.ombi.OmbiRequestedShow
import com.limadd.seerr.data.remote.ombi.OmbiResult
import com.limadd.seerr.data.remote.ombi.OmbiSearchFilter
import com.limadd.seerr.data.remote.ombi.OmbiSearchResult
import com.limadd.seerr.data.remote.ombi.OmbiShow
import com.limadd.seerr.data.remote.ombi.OmbiShowRequest
import com.limadd.seerr.data.remote.ombi.OmbiToken
import com.limadd.seerr.data.remote.ombi.OmbiUser
import com.limadd.seerr.data.repository.OmbiRepository
import com.limadd.seerr.data.repository.OmbiRequestId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class OmbiRepositoryTest {

    private class FakeOmbiApi : OmbiApiService {
        var user = OmbiUser(id = "u1", userName = "bob")
        val movieRequestCalls = mutableListOf<Triple<Int, Int, String>>()
        var movieRequestHandler: (Int, Int, String) -> OmbiPage<OmbiMovieRequest> = { _, _, _ -> OmbiPage(emptyList()) }
        var showStatusHandler: (String, Int, Int) -> OmbiPage<OmbiShowRequest> = { _, _, _ -> OmbiPage(emptyList()) }
        var showChildren: Map<Int, List<OmbiShowRequest>> = emptyMap()
        var allRequestedShowsCalled = false
        var requestMovieResult = OmbiResult(result = true, requestId = 42)
        val movieListCalls = mutableListOf<String>()
        val movieStatusCalls = mutableListOf<String>()
        val showStatusCalls = mutableListOf<String>()
        val deniedMovieDecisions = mutableListOf<OmbiDecision>()
        val deniedShowDecisions = mutableListOf<OmbiDecision>()
        val deletedMovieIds = mutableListOf<Int>()
        val deletedShowIds = mutableListOf<Int>()

        override suspend fun getVersion() = Response.success("4.53.10")
        override suspend fun signIn(login: OmbiLogin) = Response.success(OmbiToken())
        override suspend fun signInWithPlex(login: OmbiPlexLogin) = Response.success(OmbiToken())
        override suspend fun getCurrentUser() = Response.success(user)
        override suspend fun getFeatures() = Response.success(emptyList<OmbiFeature>())
        override suspend fun getMovies(list: String, position: Int, count: Int): Response<List<OmbiMovie>> {
            movieListCalls += list
            return Response.success(listOf(OmbiMovie(id = 301, title = "Upcoming $list")))
        }
        override suspend fun getShows(list: String, position: Int, count: Int) = Response.success(emptyList<OmbiShow>())
        override suspend fun search(query: String, filter: OmbiSearchFilter) = Response.success(emptyList<OmbiSearchResult>())
        override suspend fun getMovie(tmdbId: Int) = Response.success(OmbiMovie(id = tmdbId))
        override suspend fun getShow(tmdbId: Int) = Response.success(OmbiShow(id = tmdbId))
        override suspend fun getMovieRequests(count: Int, position: Int, sort: String): Response<OmbiPage<OmbiMovieRequest>> {
            movieRequestCalls += Triple(count, position, sort)
            return Response.success(movieRequestHandler(count, position, sort))
        }
        override suspend fun getMovieRequestsByStatus(status: String, count: Int, position: Int): Response<OmbiPage<OmbiMovieRequest>> {
            movieStatusCalls += status
            return Response.success(OmbiPage(emptyList()))
        }
        override suspend fun getShowRequestsByStatus(status: String, count: Int, position: Int): Response<OmbiPage<OmbiShowRequest>> {
            showStatusCalls += status
            return Response.success(showStatusHandler(status, count, position))
        }
        override suspend fun getRequestsForShow(id: Int) = Response.success(showChildren[id].orEmpty())
        override suspend fun getAllRequestedShows(): Response<List<OmbiRequestedShow>> {
            allRequestedShowsCalled = true
            return Response.success(emptyList())
        }
        override suspend fun getMovieRequest(id: Int) = Response.success(OmbiMovieRequest(id = id))
        override suspend fun getRequestCount() = Response.success(OmbiRequestCount())
        override suspend fun requestMovie(request: OmbiNewMovieRequest) = Response.success(requestMovieResult)
        override suspend fun requestShow(request: OmbiNewShowRequest) = Response.success(OmbiResult(result = true, requestId = 1))
        override suspend fun approveMovie(decision: OmbiDecision) = Response.success(OmbiResult(result = true))
        override suspend fun denyMovie(decision: OmbiDecision): Response<OmbiResult> {
            deniedMovieDecisions += decision
            return Response.success(OmbiResult(result = true))
        }
        override suspend fun approveShow(decision: OmbiDecision) = Response.success(OmbiResult(result = true))
        override suspend fun denyShow(decision: OmbiDecision): Response<OmbiResult> {
            deniedShowDecisions += decision
            return Response.success(OmbiResult(result = true))
        }
        override suspend fun deleteMovieRequest(requestId: Int): Response<Unit> {
            deletedMovieIds += requestId
            return Response.success(Unit)
        }
        override suspend fun deleteShowRequest(requestId: Int): Response<Unit> {
            deletedShowIds += requestId
            return Response.success(Unit)
        }
    }

    private suspend fun createRepo(api: FakeOmbiApi): Pair<UserPreferencesRepository, OmbiRepository> {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        prefs.savePasswordSession("http://ombi:3579", "bob", "token")
        return prefs to OmbiRepository(prefs, FakeSeerrRepository(), api)
    }

    @Test
    fun `getAllRequests paginates 4K movie requests`() = runTest {
        val api = FakeOmbiApi()
        api.movieRequestHandler = { _, position, sort ->
            if (sort != "requestedDate4k") {
                OmbiPage(emptyList())
            } else if (position == 0) {
                OmbiPage(
                    listOf(
                        OmbiMovieRequest(id = 1, title = "Normal 1", requestedDate = "2026-12-20T00:00:00", requestedDate4k = "0001-01-01T00:00:00"),
                        OmbiMovieRequest(id = 2, title = "Normal 2", requestedDate = "2026-12-21T00:00:00", requestedDate4k = "0001-01-01T00:00:00")
                    )
                )
            } else {
                OmbiPage(
                    listOf(
                        OmbiMovieRequest(id = 3, title = "4K Movie", requestedDate4k = "2026-12-30T12:00:00")
                    )
                )
            }
        }
        val (_, repo) = createRepo(api)

        val requests = repo.getAllRequests(take = 2, skip = 0, filter = "pending").getOrThrow()
        assertEquals(listOf("4K Movie"), requests.map { it.title })
        assertTrue(api.movieRequestCalls.any { it.second == 0 && it.third == "requestedDate4k" })
        assertTrue(api.movieRequestCalls.any { it.second == 2 && it.third == "requestedDate4k" })
    }

    @Test
    fun `getRequestById finds recent show request without calling getAllRequestedShows`() = runTest {
        val api = FakeOmbiApi()
        api.showStatusHandler = { status, _, _ ->
            if (status == "pending") {
                OmbiPage(listOf(OmbiShowRequest(id = 77, showId = 5, title = "The Bear")))
            } else {
                OmbiPage(emptyList())
            }
        }
        api.showChildren = mapOf(
            5 to listOf(
                OmbiShowRequest(id = 77, showId = 5, title = "The Bear", show = OmbiRequestedShow(id = 5, title = "The Bear"))
            )
        )
        val (_, repo) = createRepo(api)

        val appId = OmbiRequestId(77, OmbiRequestId.Kind.SHOW).appId
        val found = repo.getRequestById(appId).getOrThrow()
        assertEquals("The Bear", found.title)
        assertFalse(api.allRequestedShowsCalled)
    }

    @Test
    fun `createRequest respects auto-approve claims and surfaces OmbiResult errors`() = runTest {
        val api = FakeOmbiApi()
        val (prefs, repo) = createRepo(api)

        api.user = OmbiUser(id = "u1", claims = listOf(OmbiClaim("AutoApproveMovie", true)))
        val approved = repo.createRequest(MediaRequestCreateRequest("movie", 10)).getOrThrow()
        assertEquals(RequestStatus.APPROVED.code, approved.status)

        api.user = OmbiUser(id = "u1", claims = emptyList())
        val pending = repo.createRequest(MediaRequestCreateRequest("movie", 11)).getOrThrow()
        assertEquals(RequestStatus.PENDING.code, pending.status)

        api.requestMovieResult = OmbiResult(result = false, isError = true, errorMessage = "Already requested")
        val failed = repo.createRequest(MediaRequestCreateRequest("movie", 12))
        assertTrue(failed.isFailure)
        assertEquals("Already requested", failed.exceptionOrNull()?.message)

        // Ensure unconfigured guard works cleanly
        prefs.clearConfig()
        assertEquals(ServerType.SEERR, prefs.getServerConfigOnce().serverType)
        assertTrue(repo.getTrending().getOrThrow().results.isEmpty())
    }

    @Test
    fun `deleteRequest routes movie and show IDs and declineRequest forwards reason`() = runTest {
        val api = FakeOmbiApi()
        val (_, repo) = createRepo(api)
        val movieAppId = OmbiRequestId(15, OmbiRequestId.Kind.MOVIE).appId
        val showAppId = OmbiRequestId(27, OmbiRequestId.Kind.SHOW).appId

        repo.deleteRequest(movieAppId).getOrThrow()
        repo.deleteRequest(showAppId).getOrThrow()
        assertEquals(listOf(15), api.deletedMovieIds)
        assertEquals(listOf(27), api.deletedShowIds)

        repo.declineRequest(movieAppId, "Wrong edition").getOrThrow()
        repo.declineRequest(showAppId, "Duplicate").getOrThrow()
        assertEquals("Wrong edition", api.deniedMovieDecisions.single().reason)
        assertEquals("Duplicate", api.deniedShowDecisions.single().reason)
    }

    @Test
    fun `declined filter maps to denied status and getUpcomingMovies calls upcoming list`() = runTest {
        val api = FakeOmbiApi()
        val (_, repo) = createRepo(api)

        repo.getAllRequests(filter = "declined").getOrThrow()
        assertEquals(listOf("denied"), api.movieStatusCalls)
        assertEquals(listOf("denied"), api.showStatusCalls)

        val upcoming = repo.getUpcomingMovies().getOrThrow()
        assertEquals(listOf("upcoming"), api.movieListCalls)
        assertEquals(listOf("Upcoming upcoming"), upcoming.results.map { it.title })
    }
}
