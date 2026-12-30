package com.limadd.seerr.data.remote

import com.limadd.seerr.data.local.UserPreferencesRepository
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val userPreferencesRepository: UserPreferencesRepository
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val config = runBlocking {
            userPreferencesRepository.getServerConfigOnce()
        }

        val request = chain.request()
        val requestBuilder = request.newBuilder()

        // Attach API Key header if present and not already manually specified
        if (config.apiKey.isNotBlank() && request.header("X-Api-Key") == null) {
            requestBuilder.addHeader("X-Api-Key", config.apiKey)
            requestBuilder.addHeader("Api-Key", config.apiKey)
        }

        // Dynamically rewrite scheme/host/port if configured serverUrl exists
        val serverUrl = config.formattedBaseUrl
        val targetHttpUrl = serverUrl.toHttpUrlOrNull()

        if (targetHttpUrl != null) {
            val originalUrl = request.url
            val newUrl = originalUrl.newBuilder()
                .scheme(targetHttpUrl.scheme)
                .host(targetHttpUrl.host)
                .port(targetHttpUrl.port)
                .build()

            requestBuilder.url(newUrl)
        }

        requestBuilder.addHeader("Accept", "application/json")
        requestBuilder.addHeader("Content-Type", "application/json")

        return chain.proceed(requestBuilder.build())
    }
}
