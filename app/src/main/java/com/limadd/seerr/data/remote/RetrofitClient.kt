package com.limadd.seerr.data.remote

import com.limadd.seerr.data.local.UserPreferencesRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    // BASIC keeps Plex tokens, API keys and session cookies out of logcat
    private fun createLoggingInterceptor() = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    fun createOkHttpClient(userPreferencesRepository: UserPreferencesRepository): OkHttpClient {
        val logging = createLoggingInterceptor()

        return OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(userPreferencesRepository))
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun createApiService(userPreferencesRepository: UserPreferencesRepository): SeerrApiService {
        val okHttpClient = createOkHttpClient(userPreferencesRepository)

        // Dummy base URL since AuthInterceptor rewrites host dynamically to user's DataStore URL
        val dummyBaseUrl = "http://localhost/"

        return Retrofit.Builder()
            .baseUrl(dummyBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SeerrApiService::class.java)
    }

    fun createPlexApiService(): PlexApiService {
        val logging = createLoggingInterceptor()

        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl("https://plex.tv/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PlexApiService::class.java)
    }

    fun createTestApiService(serverUrl: String, apiKey: String = ""): SeerrApiService {
        var formattedUrl = serverUrl.trim()
        if (!formattedUrl.startsWith("http://") && !formattedUrl.startsWith("https://")) {
            formattedUrl = "http://$formattedUrl"
        }
        if (!formattedUrl.endsWith("/")) {
            formattedUrl = "$formattedUrl/"
        }

        val baseUrl = formattedUrl.toHttpUrlOrNull()?.toString() ?: "http://localhost/"

        val logging = createLoggingInterceptor()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val requestBuilder = chain.request().newBuilder()
                if (apiKey.isNotBlank()) {
                    requestBuilder.addHeader("X-Api-Key", apiKey.trim())
                }
                requestBuilder.addHeader("Accept", "application/json")
                chain.proceed(requestBuilder.build())
            }
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SeerrApiService::class.java)
    }
}
