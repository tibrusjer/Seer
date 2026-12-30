package com.limadd.seerr.data.remote

import com.limadd.seerr.data.model.PlexPinResponse
import com.limadd.seerr.data.model.PlexResource
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Retrofit service interface for Plex OAuth API v2 endpoints (https://plex.tv/api/v2/pins).
 */
interface PlexApiService {

    /**
     * Creates a 4-character PIN that the user enters at https://plex.tv/link.
     * Do not send `strong=true`: it returns a 25-character code that plex.tv/link does not accept.
     */
    @Headers("Accept: application/json")
    @POST("api/v2/pins")
    suspend fun createPin(
        @Header("X-Plex-Client-Identifier") clientIdentifier: String = DEFAULT_CLIENT_ID,
        @Header("X-Plex-Product") product: String = "Seerr",
        @Header("X-Plex-Device") device: String = "Android"
    ): Response<PlexPinResponse>

    @Headers("Accept: application/json")
    @GET("api/v2/pins/{pinId}")
    suspend fun checkPin(
        @Path("pinId") pinId: Long,
        @Header("X-Plex-Client-Identifier") clientIdentifier: String = DEFAULT_CLIENT_ID
    ): Response<PlexPinResponse>

    @Headers("Accept: application/json")
    @GET("api/v2/resources")
    suspend fun getResources(
        @Header("X-Plex-Token") authToken: String,
        @Header("X-Plex-Client-Identifier") clientIdentifier: String = DEFAULT_CLIENT_ID
    ): Response<List<PlexResource>>

    companion object {
        const val DEFAULT_CLIENT_ID = "seerr-android-app-client"
    }
}
