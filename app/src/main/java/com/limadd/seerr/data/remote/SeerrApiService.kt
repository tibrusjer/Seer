package com.limadd.seerr.data.remote

import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaIssueCreateRequest
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.data.model.PersonCreditsResponse
import com.limadd.seerr.data.model.PlexAuthRequest
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.PushSubscription
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.RequestResponse
import com.limadd.seerr.data.model.ServerStatus
import com.limadd.seerr.data.model.ServiceServer
import com.limadd.seerr.data.model.ServiceServerDetails
import com.limadd.seerr.data.model.User
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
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

    @DELETE("api/v1/request/{requestId}")
    suspend fun deleteRequest(
        @Path("requestId") requestId: Int
    ): Response<Unit>

    @GET("api/v1/discover/trending")
    suspend fun getTrending(
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/discover/movies")
    suspend fun getDiscoverMovies(
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/discover/movies/upcoming")
    suspend fun getUpcomingMovies(
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/discover/movies/genre/{genreId}")
    suspend fun getMoviesByGenre(
        @Path("genreId") genreId: Int,
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/discover/tv")
    suspend fun getDiscoverTv(
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/discover/tv/genre/{genreId}")
    suspend fun getTvByGenre(
        @Path("genreId") genreId: Int,
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/genres/movie")
    suspend fun getMovieGenres(): Response<List<Genre>>

    @GET("api/v1/genres/tv")
    suspend fun getTvGenres(): Response<List<Genre>>

    @GET("api/v1/search")
    suspend fun searchMedia(
        @Query("query") query: String,
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/movie/{id}")
    suspend fun getMovieDetails(
        @Path("id") id: Int
    ): Response<MediaDetails>

    @GET("api/v1/movie/{id}/recommendations")
    suspend fun getMovieRecommendations(
        @Path("id") id: Int,
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/movie/{id}/similar")
    suspend fun getSimilarMovies(
        @Path("id") id: Int,
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/tv/{id}")
    suspend fun getTvDetails(
        @Path("id") id: Int
    ): Response<MediaDetails>

    @GET("api/v1/tv/{id}/recommendations")
    suspend fun getTvRecommendations(
        @Path("id") id: Int,
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/tv/{id}/similar")
    suspend fun getSimilarTv(
        @Path("id") id: Int,
        @Query("page") page: Int? = 1
    ): Response<MediaSearchResponse>

    @GET("api/v1/person/{id}/combined_credits")
    suspend fun getPersonCredits(
        @Path("id") id: Int
    ): Response<PersonCreditsResponse>

    @GET("api/v1/service/radarr")
    suspend fun getRadarrServers(): Response<List<ServiceServer>>

    @GET("api/v1/service/radarr/{id}")
    suspend fun getRadarrServerDetails(
        @Path("id") id: Int
    ): Response<ServiceServerDetails>

    @GET("api/v1/service/sonarr")
    suspend fun getSonarrServers(): Response<List<ServiceServer>>

    @GET("api/v1/service/sonarr/{id}")
    suspend fun getSonarrServerDetails(
        @Path("id") id: Int
    ): Response<ServiceServerDetails>

    @POST("api/v1/issue")
    suspend fun createIssue(
        @Body request: MediaIssueCreateRequest
    ): Response<Unit>

    @POST("api/v1/request")
    suspend fun createRequest(
        @Body request: MediaRequestCreateRequest
    ): Response<MediaRequestCreateResponse>
}
