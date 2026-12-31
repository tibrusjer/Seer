package com.limadd.seerr.data.remote.ombi

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.remote.RetrofitClient
import com.limadd.seerr.data.remote.ServerCheck
import com.limadd.seerr.data.remote.firstAnswer
import com.limadd.seerr.data.remote.proceedWithFallback
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Points requests at the configured Ombi server (with automatic local -> remote fallback) and
 * authenticates them with either the API key or the token from signing in, which lasts a year.
 */
class OmbiAuthInterceptor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val authenticate: suspend (ServerConfig, String) -> String? = ::defaultAuthenticate
) : Interceptor {

    private val renewLock = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val config = runBlocking { userPreferencesRepository.getServerConfigOnce() }

        if (config.apiKey.isNotBlank()) {
            return chain.proceedWithFallback(config, ServerCheck.OMBI) { req ->
                req.newBuilder().header("ApiKey", config.apiKey).build()
            }
        }

        val storedToken = runBlocking { userPreferencesRepository.getSessionOnce(config.id) }
        val token = storedToken ?: renewToken(config, failedToken = null)
        val response = chain.proceedWithFallback(config, ServerCheck.OMBI) { it.withToken(token) }
        if (storedToken != null && response.code == 401) {
            val renewedToken = renewToken(config, failedToken = storedToken) ?: return response
            response.close()
            return chain.proceedWithFallback(config, ServerCheck.OMBI) { it.withToken(renewedToken) }
        }
        return response
    }

    private fun Request.withToken(token: String?): Request =
        if (token == null) this else newBuilder().header("Authorization", "Bearer $token").build()

    /** Only possible with Plex, since the app doesn't keep passwords. */
    private fun renewToken(config: ServerConfig, failedToken: String?): String? {
        val plexToken = config.plexToken?.takeIf { it.isNotBlank() } ?: return null
        synchronized(renewLock) {
            val current = runBlocking { userPreferencesRepository.getSessionOnce(config.id) }
            if (current != null && current != failedToken) return current
            return runBlocking {
                try {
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
                isServer = { !RetrofitClient.createOmbiTestService(it).getVersion().body().isNullOrBlank() },
                signIn = { url ->
                    RetrofitClient.createOmbiTestService(url)
                        .signInWithPlex(OmbiPlexLogin(plexToken))
                        .body()
                        ?.accessToken
                }
            )
    }
}
