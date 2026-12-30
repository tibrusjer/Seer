package com.limadd.seerr

import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.PlexConnection
import com.limadd.seerr.data.model.PlexPinResponse
import com.limadd.seerr.data.model.PlexResource
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.remote.PlexApiService
import com.limadd.seerr.data.repository.ServerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class ServerRepositoryTest {

    private class FakePlexApi(private val resources: List<PlexResource>) : PlexApiService {
        var lastClientId: String? = null
        override suspend fun createPin(clientIdentifier: String, product: String, device: String) =
            Response.success(PlexPinResponse())
        override suspend fun checkPin(pinId: Long, clientIdentifier: String) =
            Response.success(PlexPinResponse())
        override suspend fun getResources(authToken: String, clientIdentifier: String): Response<List<PlexResource>> {
            lastClientId = clientIdentifier
            return Response.success(resources)
        }
    }

    @Test
    fun `detects Seerr and Ombi and delegates accordingly`() = runTest {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        val seerr = FakeSeerrRepository().apply {
            testConnectionResult = Result.success(User(id = 1, username = "seerr-user"))
            currentUserResult = Result.success(User(id = 1, username = "seerr-user"))
        }
        val ombi = FakeSeerrRepository().apply {
            testConnectionResult = Result.success(User(id = 2, username = "ombi-user"))
            currentUserResult = Result.success(User(id = 2, username = "ombi-user"))
        }
        val repo = ServerRepository(
            userPreferencesRepository = prefs,
            seerr = seerr,
            ombi = ombi,
            plexApiService = FakePlexApi(emptyList()),
            probeServer = { url ->
                when {
                    url.contains(":5055") -> ServerType.SEERR
                    url.contains(":3579") -> ServerType.OMBI
                    else -> null
                }
            }
        )

        assertEquals("seerr-user", repo.testConnection("http://nas:5055", "k").getOrNull()?.username)
        assertEquals("ombi-user", repo.testConnection("http://nas:3579", "k").getOrNull()?.username)

        val unknown = repo.testConnection("http://nas:9999", "k")
        assertTrue(unknown.isFailure)
        assertTrue(unknown.exceptionOrNull()?.message.orEmpty().contains("No Seerr or Ombi"))

        repo.saveServerConfig("http://nas:3579", "key")
        assertEquals(ServerType.OMBI, repo.getServerConfigOnce().serverType)
        assertEquals("ombi-user", repo.getCurrentUser().getOrNull()?.username)
    }

    @Test
    fun `findServer scans only private Plex server hosts with persisted client id`() = runTest {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        val probed = mutableListOf<String>()
        val plexApi = FakePlexApi(
            listOf(
                PlexResource(
                    provides = "server",
                    connections = listOf(
                        PlexConnection("203.0.113.10"),
                        PlexConnection("192.168.1.50")
                    )
                ),
                PlexResource(
                    provides = "client",
                    connections = listOf(PlexConnection("192.168.1.99"))
                )
            )
        )
        val repo = ServerRepository(
            userPreferencesRepository = prefs,
            seerr = FakeSeerrRepository(),
            ombi = FakeSeerrRepository(),
            plexApiService = plexApi,
            probeServer = { url ->
                probed += url
                if (url == "http://192.168.1.50:3579") ServerType.OMBI else null
            }
        )

        val found = repo.findServer("plex-token")
        assertEquals("http://192.168.1.50:3579", found)
        assertTrue(probed.none { it.contains("203.0.113.10") })
        assertTrue(probed.none { it.contains("192.168.1.99") })
        assertEquals(prefs.getOrCreatePlexClientId(), plexApi.lastClientId)
    }
}
