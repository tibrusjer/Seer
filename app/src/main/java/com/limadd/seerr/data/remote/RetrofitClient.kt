package com.limadd.seerr.data.remote

import com.limadd.seerr.BuildConfig
import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.remote.ombi.OmbiApiService
import com.limadd.seerr.data.remote.ombi.OmbiAuthInterceptor
import com.squareup.moshi.Moshi
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    /** The auth interceptors replace this with the configured server. */
    private const val PLACEHOLDER_URL = "http://localhost/"

    private val moshi: Moshi by lazy { Moshi.Builder().build() }

    /** Shared connection pool and dispatcher across all clients. */
    private val rawBaseClient: OkHttpClient by lazy { OkHttpClient.Builder().build() }

    private val baseClient: OkHttpClient by lazy {
        rawBaseClient.newBuilder()
            .apply {
                if (BuildConfig.DEBUG) {
                    // BASIC keeps Plex tokens, API keys, passwords and sessions out of logcat
                    addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
                }
            }
            .build()
    }

    /** For the connected Seerr server. */
    fun createApiService(userPreferencesRepository: UserPreferencesRepository): SeerrApiService =
        create(PLACEHOLDER_URL, AuthInterceptor(userPreferencesRepository))

    /** For the connected Ombi server. */
    fun createOmbiService(userPreferencesRepository: UserPreferencesRepository): OmbiApiService =
        create(PLACEHOLDER_URL, OmbiAuthInterceptor(userPreferencesRepository))

    fun createPlexApiService(): PlexApiService = create("https://plex.tv/")

    /** For checking updates of this app. */
    fun createGitHubApiService(): GitHubApiService = create("https://api.github.com/")

    /** For downloading release APKs without the logging interceptor and with a longer read timeout. */
    fun createGitHubDownloadService(): GitHubApiService =
        create("https://api.github.com/", timeoutSeconds = 60, parent = rawBaseClient)

    /** For a Seerr server that isn't connected yet. */
    fun createTestApiService(serverUrl: String, apiKey: String = ""): SeerrApiService =
        create(serverUrl.toBaseUrl(), headerInterceptor("X-Api-Key", apiKey.trim()), timeoutSeconds = 10)

    /** For an Ombi server that isn't connected yet. */
    fun createOmbiTestService(serverUrl: String, apiKey: String = "", token: String = ""): OmbiApiService =
        create(
            serverUrl.toBaseUrl(),
            if (token.isNotBlank()) {
                headerInterceptor("Authorization", "Bearer $token")
            } else {
                headerInterceptor("ApiKey", apiKey.trim())
            },
            timeoutSeconds = 10
        )

    private fun String.toBaseUrl(): String =
        ServerConfig(serverUrl = this).formattedBaseUrl.toHttpUrlOrNull()?.toString() ?: PLACEHOLDER_URL

    private fun headerInterceptor(name: String, value: String) = Interceptor { chain ->
        val request = chain.request().newBuilder().header("Accept", "application/json")
        if (value.isNotBlank()) request.header(name, value)
        chain.proceed(request.build())
    }

    private inline fun <reified T> create(
        baseUrl: String,
        interceptor: Interceptor? = null,
        timeoutSeconds: Long = 15,
        parent: OkHttpClient = baseClient
    ): T {
        val client = parent.newBuilder()
            .apply { interceptor?.let { addInterceptor(it) } }
            .connectTimeout(timeoutSeconds.coerceAtMost(15), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(T::class.java)
    }
}
