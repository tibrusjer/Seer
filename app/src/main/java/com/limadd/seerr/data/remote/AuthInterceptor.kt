package com.limadd.seerr.data.remote

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.model.PlexAuthRequest
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Remembers when a server's fallback URL had to be used so away-from-home calls don't stall on LAN.
 */
internal object ActiveServerUrlCache {
    private const val FALLBACK_TTL_MILLIS = 2 * 60 * 1000L
    private val fallbackUntil = ConcurrentHashMap<String, Long>()

    fun preferFallback(config: ServerConfig): Boolean {
        val until = fallbackUntil[cacheKey(config)] ?: return false
        return System.currentTimeMillis() < until
    }

    fun markFallback(config: ServerConfig) {
        fallbackUntil[cacheKey(config)] = System.currentTimeMillis() + FALLBACK_TTL_MILLIS
    }

    fun markPrimary(config: ServerConfig) {
        fallbackUntil.remove(cacheKey(config))
    }

    fun clear() = fallbackUntil.clear()

    private fun cacheKey(config: ServerConfig): String = "${config.id}|${config.serverUrl}|${config.fallbackUrl}"
}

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
            return chain.proceedWithFallback(config) { req ->
                req.newBuilder().header("X-Api-Key", config.apiKey).build()
            }
        }

        val storedCookie = runBlocking { userPreferencesRepository.getSessionOnce() }
        val cookie = storedCookie ?: renewSession(config, failedCookie = null)
        val response = chain.proceedWithFallback(config) { it.withCookie(cookie) }

        // Sessions expire; Seerr answers 401 or 403 ("Please sign in.") when that happens.
        // Skip renewal on 403 permission denials.
        val shouldRenew = storedCookie != null &&
            (response.code == 401 || (response.code == 403 && !response.isPermissionDenied()))
        if (shouldRenew) {
            val renewedCookie = renewSession(config, failedCookie = storedCookie) ?: return response
            response.close()
            return chain.proceedWithFallback(config) { it.withCookie(renewedCookie) }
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
        suspend fun defaultAuthenticate(config: ServerConfig, plexToken: String): String? {
            val targets = listOfNotNull(config.serverUrl, config.fallbackUrl.takeIf { it.isNotBlank() })
            for (url in targets) {
                val cookie = runCatching {
                    RetrofitClient.createTestApiService(url)
                        .authenticateWithPlex(PlexAuthRequest(authToken = plexToken))
                        .takeIf { it.isSuccessful }
                        ?.headers()
                        ?.sessionCookie()
                }.getOrNull()
                if (cookie != null) return cookie
            }
            return null
        }
    }
}

/** Sends the request to the primary URL, falling back to [ServerConfig.fallbackUrl] on I/O failure. */
internal fun Interceptor.Chain.proceedWithFallback(
    config: ServerConfig,
    decorate: (Request) -> Request
): Response {
    val primary = config.formattedBaseUrl
    val fallback = config.formattedFallbackUrl
    if (fallback == null) {
        return proceed(decorate(request().forBaseUrl(primary)))
    }

    val preferFallback = ActiveServerUrlCache.preferFallback(config)
    val firstUrl = if (preferFallback) fallback else primary
    val secondUrl = if (preferFallback) primary else fallback
    val firstChain = if (!preferFallback) withConnectTimeout(3, TimeUnit.SECONDS) else this

    return try {
        val response = firstChain.proceed(decorate(request().forBaseUrl(firstUrl)))
        if (preferFallback) ActiveServerUrlCache.markFallback(config) else ActiveServerUrlCache.markPrimary(config)
        response
    } catch (_: IOException) {
        val response = proceed(decorate(request().forBaseUrl(secondUrl)))
        if (secondUrl == fallback) ActiveServerUrlCache.markFallback(config) else ActiveServerUrlCache.markPrimary(config)
        response
    }
}

/** Sends the request to [baseUrl], which may live under a path such as /ombi. */
internal fun Request.forBaseUrl(baseUrl: String): Request {
    val builder = newBuilder()
        .header("Accept", "application/json")
        .header("Content-Type", "application/json")

    baseUrl.toHttpUrlOrNull()?.let { target ->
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
