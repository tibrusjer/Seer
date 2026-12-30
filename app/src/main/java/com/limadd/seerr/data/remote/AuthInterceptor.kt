package com.limadd.seerr.data.remote

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.PlexAuthRequest
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Points requests at the configured server and authenticates them with either the API key
 * or the session cookie obtained by signing in with Plex.
 */
class AuthInterceptor(
    private val userPreferencesRepository: UserPreferencesRepository
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val config = runBlocking { userPreferencesRepository.getServerConfigOnce() }
        val request = chain.request().forServer(config)

        if (config.apiKey.isNotBlank()) {
            return chain.proceed(
                request.newBuilder().header("X-Api-Key", config.apiKey).build()
            )
        }

        val storedCookie = runBlocking { userPreferencesRepository.getSessionOnce() }
        val cookie = storedCookie ?: renewSession(config)
        val response = chain.proceed(request.withCookie(cookie))

        // Sessions expire; Seerr answers 401 or 403 when that happens. Sign in again once.
        if (storedCookie != null && (response.code == 401 || response.code == 403)) {
            val renewedCookie = renewSession(config) ?: return response
            response.close()
            return chain.proceed(request.withCookie(renewedCookie))
        }
        return response
    }

    private fun Request.withCookie(cookie: String?): Request =
        if (cookie == null) this else newBuilder().header("Cookie", cookie).build()

    private fun renewSession(config: ServerConfig): String? {
        val plexToken = config.plexToken?.takeIf { it.isNotBlank() } ?: return null
        return runBlocking {
            try {
                RetrofitClient.createTestApiService(config.serverUrl)
                    .authenticateWithPlex(PlexAuthRequest(authToken = plexToken))
                    .takeIf { it.isSuccessful }
                    ?.headers()
                    ?.sessionCookie()
                    ?.also { userPreferencesRepository.saveSession(it) }
            } catch (_: Exception) {
                // Fall through to the original response so the caller sees the auth error
                null
            }
        }
    }
}

/** Sends the request to the configured server, which may live under a path such as /ombi. */
internal fun Request.forServer(config: ServerConfig): Request {
    val builder = newBuilder()
        .header("Accept", "application/json")
        .header("Content-Type", "application/json")

    config.formattedBaseUrl.toHttpUrlOrNull()?.let { target ->
        builder.url(
            url.newBuilder()
                .scheme(target.scheme)
                .host(target.host)
                .port(target.port)
                .encodedPath(target.encodedPath.trimEnd('/') + url.encodedPath)
                .build()
        )
    }
    return builder.build()
}
