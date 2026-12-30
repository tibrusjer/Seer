package com.limadd.seerr.data.remote

import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.RequestResponse
import com.limadd.seerr.data.model.ServerStatus
import com.limadd.seerr.data.model.StatusUpdateRequest
import com.limadd.seerr.data.model.User
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface SeerrApiService {

    @GET("api/v1/auth/me")
    suspend fun getAuthMe(
        @Header("X-Api-Key") apiKey: String? = null
    ): Response<User>

    @GET("api/v1/status")
    suspend fun getStatus(): Response<ServerStatus>

    @GET("api/v1/request")
    suspend fun getRequests(
        @Query("take") take: Int? = 20,
        @Query("skip") skip: Int? = 0,
        @Query("filter") filter: String? = "pending",
        @Query("sort") sort: String? = "added"
    ): Response<RequestResponse>

    @GET("api/v1/request/count")
    suspend fun getRequestCount(): Response<RequestCountResponse>

    @GET("api/v1/request/{requestId}")
    suspend fun getRequestById(
        @Path("requestId") requestId: Int
    ): Response<MediaRequest>

    @POST("api/v1/request/{requestId}/approve")
    suspend fun approveRequest(
        @Path("requestId") requestId: Int
    ): Response<MediaRequest>

    @POST("api/v1/request/{requestId}/decline")
    suspend fun declineRequest(
        @Path("requestId") requestId: Int
    ): Response<MediaRequest>

    @POST("api/v1/request/{requestId}/{status}")
    suspend fun updateRequestStatus(
        @Path("requestId") requestId: Int,
        @Path("status") status: String, // "approve" or "decline"
        @Body body: StatusUpdateRequest? = null
    ): Response<MediaRequest>

    @GET("api/v1/movie/{tmdbId}")
    suspend fun getMovieDetails(
        @Path("tmdbId") tmdbId: Int
    ): Response<MediaInfo>

    @GET("api/v1/tv/{tvId}")
    suspend fun getTvDetails(
        @Path("tvId") tvId: Int
    ): Response<MediaInfo>
}
