package com.limadd.seerr.data.remote

import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.data.model.PlexAuthRequest
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.PushSubscription
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.RequestResponse
import com.limadd.seerr.data.model.ServerStatus
import com.limadd.seerr.data.model.StatusUpdateRequest
import com.limadd.seerr.data.model.User
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface SeerrApiService {

    @GET("api/v1/auth/me")
    suspend fun getAuthMe(): Response<User>

    @POST("api/v1/auth/plex")
    suspend fun authenticateWithPlex(
        @Body body: PlexAuthRequest
    ): Response<User>

    @GET("api/v1/status")
    suspend fun getStatus(): Response<ServerStatus>

    @GET("api/v1/settings/public")
    suspend fun getPublicSettings(): Response<PublicSettings>

    @POST("api/v1/user/registerPushSubscription")
    suspend fun registerPushSubscription(
        @Body subscription: PushSubscription
    ): Response<Unit>

    @GET("api/v1/request")
    suspend fun getRequests(
        @Query("take") take: Int? = 20,
        @Query("skip") skip: Int? = 0,
        @Query("filter") filter: String? = "pending",
        @Query("sort") sort: String? = "added",
        @Query("requestedBy") requestedBy: Int? = null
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

    @GET("api/v1/discover/trending")
    suspend fun getTrending(
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/discover/movies")
    suspend fun getDiscoverMovies(
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/discover/tv")
    suspend fun getDiscoverTv(
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/search")
    suspend fun searchMedia(
        @Query("query") query: String,
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/movie/{id}")
    suspend fun getMovieDetails(
        @Path("id") id: Int
    ): Response<MediaDetails>

    @GET("api/v1/tv/{id}")
    suspend fun getTvDetails(
        @Path("id") id: Int
    ): Response<MediaDetails>

    @POST("api/v1/request")
    suspend fun createRequest(
        @Body request: MediaRequestCreateRequest
    ): Response<MediaRequestCreateResponse>
}
