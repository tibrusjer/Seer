package com.limadd.seerr

import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.remote.ActiveServerUrlCache
import com.limadd.seerr.data.remote.AuthInterceptor
import com.limadd.seerr.data.remote.ombi.OmbiAuthInterceptor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class AuthInterceptorTest {

    @Before
    fun setUp() {
        ActiveServerUrlCache.clear()
    }

    @After
    fun tearDown() {
        ActiveServerUrlCache.clear()
    }

    private fun client(auth: Interceptor, backend: Interceptor): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(auth)
            .addInterceptor(backend)
            .build()

    private fun response(request: Request, code: Int, body: String = "{}"): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("HTTP $code")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    @Test
    fun `rewrites subpath URL and attaches Seerr API key`() = runTest {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        prefs.saveServerConfig("https://media.example.com/seerr", "secret-key", null, ServerType.SEERR)

        var seenUrl = ""
        var seenKey: String? = null
        val ok = client(
            AuthInterceptor(prefs)
        ) { chain ->
            seenUrl = chain.request().url.toString()
            seenKey = chain.request().header("X-Api-Key")
            response(chain.request(), 200)
        }

        ok.newCall(Request.Builder().url("http://localhost/api/v1/request").build()).execute().close()
        assertEquals("https://media.example.com/seerr/api/v1/request", seenUrl)
        assertEquals("secret-key", seenKey)
    }

    @Test
    fun `Seerr renews once under concurrent 401s`() = runTest {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        prefs.savePlexSession("http://nas:5055", "plex-tok", "connect.sid=expired", ServerType.SEERR)

        val renewals = AtomicInteger(0)
        val ok = client(
            AuthInterceptor(prefs) { _, _ ->
                renewals.incrementAndGet()
                delay(50.milliseconds)
                "connect.sid=fresh"
            }
        ) { chain ->
            val cookie = chain.request().header("Cookie")
            response(chain.request(), if (cookie == "connect.sid=fresh") 200 else 401)
        }

        val ready = CountDownLatch(2)
        val go = CountDownLatch(1)
        val codes = IntArray(2)
        val threads = (0..1).map { i ->
            Thread {
                ready.countDown()
                go.await()
                ok.newCall(Request.Builder().url("http://localhost/api/v1/auth/me").build()).execute().use {
                    codes[i] = it.code
                }
            }.also { it.start() }
        }
        ready.await()
        go.countDown()
        threads.forEach { it.join() }

        assertEquals(200, codes[0])
        assertEquals(200, codes[1])
        assertEquals(1, renewals.get())
    }

    @Test
    fun `Seerr 403 renews for sign-in error but not for permission denial`() = runTest {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        prefs.savePlexSession("http://nas:5055", "plex-tok", "connect.sid=old", ServerType.SEERR)

        val renewals = AtomicInteger(0)
        var mode = "permission"
        val ok = client(
            AuthInterceptor(prefs) { _, _ ->
                renewals.incrementAndGet()
                "connect.sid=new"
            }
        ) { chain ->
            val cookie = chain.request().header("Cookie")
            when {
                mode == "permission" -> response(chain.request(), 403, """{"message":"You do not have permission."}""")
                cookie == "connect.sid=new" -> response(chain.request(), 200)
                else -> response(chain.request(), 403, """{"message":"Please sign in."}""")
            }
        }

        ok.newCall(Request.Builder().url("http://localhost/api/v1/request").build()).execute().use {
            assertEquals(403, it.code)
        }
        assertEquals(0, renewals.get())

        mode = "expired"
        ok.newCall(Request.Builder().url("http://localhost/api/v1/request").build()).execute().use {
            assertEquals(200, it.code)
        }
        assertEquals(1, renewals.get())
    }

    @Test
    fun `Ombi rewrites subpath URL and renews once under concurrent 401s`() = runTest {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        prefs.savePlexSession("http://nas:3579/ombi", "plex-tok", "old-jwt", ServerType.OMBI)

        val renewals = AtomicInteger(0)
        var seenUrl = ""
        val ok = client(
            OmbiAuthInterceptor(prefs) { _, _ ->
                renewals.incrementAndGet()
                delay(50.milliseconds)
                "new-jwt"
            }
        ) { chain ->
            seenUrl = chain.request().url.toString()
            val auth = chain.request().header("Authorization")
            response(chain.request(), if (auth == "Bearer new-jwt") 200 else 401)
        }

        val ready = CountDownLatch(2)
        val go = CountDownLatch(1)
        val codes = IntArray(2)
        val threads = (0..1).map { i ->
            Thread {
                ready.countDown()
                go.await()
                ok.newCall(Request.Builder().url("http://localhost/api/v1/Identity").build()).execute().use {
                    codes[i] = it.code
                }
            }.also { it.start() }
        }
        ready.await()
        go.countDown()
        threads.forEach { it.join() }

        assertEquals("http://nas:3579/ombi/api/v1/Identity", seenUrl)
        assertEquals(200, codes[0])
        assertEquals(200, codes[1])
        assertEquals(1, renewals.get())
    }

    @Test
    fun `Seerr falls back to remote URL on IO failure and caches fallback`() = runTest {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        prefs.saveServerConfig(
            serverUrl = "http://192.168.1.50:5055",
            apiKey = "secret-key",
            plexToken = null,
            serverType = ServerType.SEERR,
            fallbackUrl = "https://seerr.example.com"
        )

        val attemptedUrls = mutableListOf<String>()
        val ok = client(AuthInterceptor(prefs)) { chain ->
            val url = chain.request().url.toString()
            attemptedUrls += url
            if (url.startsWith("http://192.168.1.50:5055")) throw IOException("LAN unreachable")
            response(chain.request(), 200)
        }

        ok.newCall(Request.Builder().url("http://localhost/api/v1/request").build()).execute().use {
            assertEquals(200, it.code)
        }
        assertEquals(
            listOf("http://192.168.1.50:5055/api/v1/request", "https://seerr.example.com/api/v1/request"),
            attemptedUrls
        )

        attemptedUrls.clear()
        ok.newCall(Request.Builder().url("http://localhost/api/v1/status").build()).execute().use {
            assertEquals(200, it.code)
        }
        assertEquals(listOf("https://seerr.example.com/api/v1/status"), attemptedUrls)
    }

    @Test
    fun `Ombi falls back to remote URL on IO failure and caches fallback`() = runTest {
        val prefs = UserPreferencesRepository(InMemoryPreferencesDataStore())
        prefs.saveServerConfig(
            serverUrl = "http://192.168.1.60:3579/ombi",
            apiKey = "ombi-key",
            plexToken = null,
            serverType = ServerType.OMBI,
            fallbackUrl = "https://ombi.example.com/ombi"
        )

        val attemptedUrls = mutableListOf<String>()
        val ok = client(OmbiAuthInterceptor(prefs)) { chain ->
            val url = chain.request().url.toString()
            attemptedUrls += url
            if (url.startsWith("http://192.168.1.60:3579")) throw IOException("LAN unreachable")
            response(chain.request(), 200)
        }

        ok.newCall(Request.Builder().url("http://localhost/api/v1/Identity").build()).execute().use {
            assertEquals(200, it.code)
        }
        assertEquals(
            listOf(
                "http://192.168.1.60:3579/ombi/api/v1/Identity",
                "https://ombi.example.com/ombi/api/v1/Identity"
            ),
            attemptedUrls
        )

        attemptedUrls.clear()
        ok.newCall(Request.Builder().url("http://localhost/api/v1/Request/count").build()).execute().use {
            assertEquals(200, it.code)
        }
        assertEquals(listOf("https://ombi.example.com/ombi/api/v1/Request/count"), attemptedUrls)
    }
}
