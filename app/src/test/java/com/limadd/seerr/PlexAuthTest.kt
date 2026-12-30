package com.limadd.seerr

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.PlexAuthRequest
import com.limadd.seerr.data.model.PlexConnection
import com.limadd.seerr.data.model.PlexPinResponse
import com.limadd.seerr.data.model.PlexResource
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.model.localServerHosts
import com.limadd.seerr.data.remote.PlexApiService
import com.limadd.seerr.data.remote.sessionCookie
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
class PlexAuthTest {

    @Test
    fun `PlexPinResponse parses validAuthToken correctly`() {
        val camelPin = PlexPinResponse(id = 100, code = "CODE1", authToken = "camel_token_123")
        assertEquals("camel_token_123", camelPin.validAuthToken)

        val snakePin = PlexPinResponse(id = 101, code = "CODE2", authTokenSnake = "snake_token_456")
        assertEquals("snake_token_456", snakePin.validAuthToken)

        val nullPin = PlexPinResponse(id = 102, code = "CODE3")
        assertNull(nullPin.validAuthToken)
    }

    @Test
    fun `PlexPinResponse links to the approval page with the code included`() {
        assertEquals(
            "https://watch.plex.tv/account/link?pin=A1B2",
            PlexPinResponse(code = "A1B2").verificationUrl
        )
    }

    @Test
    fun `createPin asks Plex for the short code that people can type`() = runTest {
        var sent: Request? = null
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            sent = chain.request()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(201)
                .message("Created")
                .body("""{"id":1,"code":"a1b2"}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val api = Retrofit.Builder()
            .baseUrl("https://plex.tv/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(PlexApiService::class.java)

        assertEquals("a1b2", api.createPin().body()?.code)
        assertEquals("/api/v2/pins", sent?.url?.encodedPath)
        // "strong" would return a long code that plex.tv/link does not accept
        assertNull(sent?.url?.queryParameter("strong"))
        assertEquals(0L, sent?.body?.contentLength())
    }

    @Test
    fun `localServerHosts keeps only home network addresses of Plex servers`() {
        val resources = listOf(
            PlexResource(
                provides = "server",
                connections = listOf(
                    PlexConnection("192.168.1.10"),
                    PlexConnection("192.168.1.10"),
                    PlexConnection("172.17.0.2"),
                    PlexConnection("172.32.0.2"),
                    PlexConnection("203.0.113.7"),
                    PlexConnection(null)
                )
            ),
            PlexResource(provides = "client,player", connections = listOf(PlexConnection("192.168.1.20")))
        )
        assertEquals(listOf("192.168.1.10", "172.17.0.2"), resources.localServerHosts())
    }

    @Test
    fun `sessionCookie extracts only the Seerr session from Set-Cookie headers`() {
        val headers = Headers.headersOf(
            "Set-Cookie", "XSRF-TOKEN=abc; Path=/",
            "Set-Cookie", "connect.sid=s%3Asession.sig; Path=/; HttpOnly"
        )
        assertEquals("connect.sid=s%3Asession.sig", headers.sessionCookie())
        assertNull(Headers.headersOf("Set-Cookie", "XSRF-TOKEN=abc").sessionCookie())
    }

    @Test
    fun `ServerConfig isValid returns true when Plex token is provided without API key`() {
        val configWithPlex = ServerConfig(
            serverUrl = "http://seerr.local:5055",
            apiKey = "",
            plexToken = "plex_secret_token"
        )
        assertTrue(configWithPlex.isValid)
        assertEquals("plex_secret_token", configWithPlex.plexAuthToken)
    }

    @Test
    fun `ServerConfig isValid returns false when serverUrl is blank`() {
        val invalidConfig = ServerConfig(
            serverUrl = "",
            apiKey = "key123",
            plexToken = "token123"
        )
        assertFalse(invalidConfig.isValid)
    }

    @Test
    fun `PlexAuthRequest initializes authToken`() {
        val request = PlexAuthRequest(authToken = "my_plex_auth_token")
        assertEquals("my_plex_auth_token", request.authToken)
    }

    @Test
    fun `FakeSeerrRepository methods createPlexPin checkPlexPin and authenticateWithPlex succeed`() = runTest {
        val repository = FakeSeerrRepository()

        repository.createPlexPinResult = Result.success(PlexPinResponse(id = 555, code = "PIN555"))
        val createResult = repository.createPlexPin()
        assertTrue(createResult.isSuccess)
        assertEquals("PIN555", createResult.getOrNull()?.code)

        repository.checkPlexPinResult = Result.success(PlexPinResponse(id = 555, code = "PIN555", authToken = "verified_token"))
        val checkResult = repository.checkPlexPin(555L)
        assertTrue(checkResult.isSuccess)
        assertEquals("verified_token", checkResult.getOrNull()?.validAuthToken)

        repository.authenticateWithPlexResult = Result.success(User(id = 7, username = "PlexUser7"))
        val authResult = repository.authenticateWithPlex("http://seerr.local:5055", "verified_token")
        assertTrue(authResult.isSuccess)
        assertEquals("PlexUser7", authResult.getOrNull()?.username)
    }
}
