package com.limadd.seerr.data.remote.ombi

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.remote.RetrofitClient
import com.limadd.seerr.data.remote.forServer
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Points requests at the configured Ombi server and authenticates them with either the API key
 * or the token from signing in, which lasts a year.
 */
class OmbiAuthInterceptor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val authenticate: suspend (ServerConfig, String) -> String? = ::defaultAuthenticate
) : Interceptor {

    private val renewLock = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val config = runBlocking { userPreferencesRepository.getServerConfigOnce() }
        val request = chain.request().forServer(config)

        if (config.apiKey.isNotBlank()) {
            return chain.proceed(request.newBuilder().header("ApiKey", config.apiKey).build())
        }

        val storedToken = runBlocking { userPreferencesRepository.getSessionOnce() }
        val response = chain.proceed(request.withToken(storedToken ?: renewToken(config, failedToken = null)))
        if (storedToken != null && response.code == 401) {
            val renewedToken = renewToken(config, failedToken = storedToken) ?: return response
            response.close()
            return chain.proceed(request.withToken(renewedToken))
        }
        return response
    }

    private fun Request.withToken(token: String?): Request =
        if (token == null) this else newBuilder().header("Authorization", "Bearer $token").build()

    /** Only possible with Plex, since the app doesn't keep passwords. */
    private fun renewToken(config: ServerConfig, failedToken: String?): String? {
        val plexToken = config.plexToken?.takeIf { it.isNotBlank() } ?: return null
        synchronized(renewLock) {
            val current = runBlocking { userPreferencesRepository.getSessionOnce() }
            if (current != null && current != failedToken) return current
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
            RetrofitClient.createOmbiTestService(config.serverUrl)
                .signInWithPlex(OmbiPlexLogin(plexToken))
                .body()
                ?.accessToken
    }
}
