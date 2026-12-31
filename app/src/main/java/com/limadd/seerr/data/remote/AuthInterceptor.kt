package com.limadd.seerr.data.remote

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.PlexAuthRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Points requests at the configured server (with automatic local -> remote fallback) and
 * authenticates them with either the API key or the session cookie obtained by signing in with Plex.
 */
class AuthInterceptor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val authenticate: suspend (ServerConfig, String) -> String? = ::defaultAuthenticate
) : Interceptor {

    private val renewLock = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val config = runBlocking { userPreferencesRepository.getServerConfigOnce() }

        if (config.apiKey.isNotBlank()) {
            return chain.proceedWithFallback(config, ServerCheck.SEERR) { req ->
                req.newBuilder().header("X-Api-Key", config.apiKey).build()
            }
        }

        val storedCookie = runBlocking { userPreferencesRepository.getSessionOnce(config.id) }
        val cookie = storedCookie ?: renewSession(config, failedCookie = null)
        val response = chain.proceedWithFallback(config, ServerCheck.SEERR) { it.withCookie(cookie) }

        // Sessions expire; Seerr answers 401 or 403 ("Please sign in.") when that happens.
        // Skip renewal on 403 permission denials.
        val shouldRenew = storedCookie != null &&
            (response.code == 401 || (response.code == 403 && !response.isPermissionDenied()))
        if (shouldRenew) {
            val renewedCookie = renewSession(config, failedCookie = storedCookie) ?: return response
            response.close()
            return chain.proceedWithFallback(config, ServerCheck.SEERR) { it.withCookie(renewedCookie) }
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
            val current = runBlocking { userPreferencesRepository.getSessionOnce(config.id) }
            if (current != null && current != failedCookie) return current
            return runBlocking {
                try {
                    // The user may switch to another server while this is on its way
                    authenticate(config, plexToken)
                        ?.also { userPreferencesRepository.saveSession(it, config.id) }
                } catch (_: Exception) {
                    // Fall through to the original response so the caller sees the auth error
                    null
                }
            }
        }
    }

    private companion object {
        suspend fun defaultAuthenticate(config: ServerConfig, plexToken: String): String? =
            config.firstAnswer(
                isServer = { RetrofitClient.createTestApiService(it).getStatus().body()?.version != null },
                signIn = { url ->
                    RetrofitClient.createTestApiService(url)
                        .authenticateWithPlex(PlexAuthRequest(authToken = plexToken))
                        .takeIf { it.isSuccessful }
                        ?.headers()
                        ?.sessionCookie()
                }
            )
    }
}

/**
 * Signs in at the home address, or else at the fallback. With a fallback, the home address only gets the
 * Plex token after it turned out to be the server.
 */
internal suspend fun ServerConfig.firstAnswer(
    isServer: suspend (url: String) -> Boolean,
    signIn: suspend (url: String) -> String?
): String? {
    val hasFallback = fallbackUrl.isNotBlank()
    if (!hasFallback || runCatching { isServer(serverUrl) }.getOrDefault(false)) {
        runCatching { signIn(serverUrl) }.getOrNull()?.let { return it }
    }
    return if (hasFallback) runCatching { signIn(fallbackUrl) }.getOrNull() else null
}
