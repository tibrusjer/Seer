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
    private val userPreferencesRepository: UserPreferencesRepository,
    private val authenticate: suspend (ServerConfig, String) -> String? = ::defaultAuthenticate
) : Interceptor {

    private val renewLock = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val config = runBlocking { userPreferencesRepository.getServerConfigOnce() }
        val request = chain.request().forServer(config)

        if (config.apiKey.isNotBlank()) {
            return chain.proceed(
                request.newBuilder().header("X-Api-Key", config.apiKey).build()
            )
        }

        val storedCookie = runBlocking { userPreferencesRepository.getSessionOnce() }
        val cookie = storedCookie ?: renewSession(config, failedCookie = null)
        val response = chain.proceed(request.withCookie(cookie))

        // Sessions expire; Seerr answers 401 or 403 ("Please sign in.") when that happens.
        // Skip renewal on 403 permission denials.
        val shouldRenew = storedCookie != null &&
            (response.code == 401 || (response.code == 403 && !response.isPermissionDenied()))
        if (shouldRenew) {
            val renewedCookie = renewSession(config, failedCookie = storedCookie) ?: return response
            response.close()
            return chain.proceed(request.withCookie(renewedCookie))
        }
        return response
    }

    private fun Request.withCookie(cookie: String?): Request =
        if (cookie == null) this else newBuilder().header("Cookie", cookie).build()

    private fun Response.isPermissionDenied(): Boolean {
        val body = runCatching { peekBody(512).string() }.getOrNull().orEmpty()
        return body.contains("permission", ignoreCase = true)
    }

    private fun renewSession(config: ServerConfig, failedCookie: String?): String? {
        val plexToken = config.plexToken?.takeIf { it.isNotBlank() } ?: return null
        synchronized(renewLock) {
            val current = runBlocking { userPreferencesRepository.getSessionOnce() }
            if (current != null && current != failedCookie) return current
            return runBlocking {
                try {
                    authenticate(config, plexToken)
                        ?.also { userPreferencesRepository.saveSession(it) }
                } catch (_: Exception) {
                    // Fall through to the original response so the caller sees the auth error
                    null
                }
            }
        }
    }

    private companion object {
        suspend fun defaultAuthenticate(config: ServerConfig, plexToken: String): String? =
            RetrofitClient.createTestApiService(config.serverUrl)
                .authenticateWithPlex(PlexAuthRequest(authToken = plexToken))
                .takeIf { it.isSuccessful }
                ?.headers()
                ?.sessionCookie()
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
