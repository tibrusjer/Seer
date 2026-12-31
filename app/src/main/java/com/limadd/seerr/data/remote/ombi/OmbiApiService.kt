package com.limadd.seerr.data.remote.ombi

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * The parts of Ombi's API the app uses (Ombi 4). Unknown addresses don't give a 404 but Ombi's web page.
 */
interface OmbiApiService {

    /** The version, e.g. "4.53.10". Needs no sign-in. */
    @GET("api/v1/Status/info")
    suspend fun getVersion(): Response<String>

    @POST("api/v1/Token")
    suspend fun signIn(@Body login: OmbiLogin): Response<OmbiToken>

    @POST("api/v1/Token/plextoken")
    suspend fun signInWithPlex(@Body login: OmbiPlexLogin): Response<OmbiToken>

    @GET("api/v1/Identity")
    suspend fun getCurrentUser(): Response<OmbiUser>

    @GET("api/v2/Features")
    suspend fun getFeatures(): Response<List<OmbiFeature>>

    /** [list] is popular, nowplaying, toprated or upcoming. */
    @GET("api/v2/Search/movie/{list}/{position}/{count}")
    suspend fun getMovies(
        @Path("list") list: String,
        @Path("position") position: Int,
        @Path("count") count: Int
    ): Response<List<OmbiMovie>>

    /** [list] is popular, trending, anticipated or mostwatched. */
    @GET("api/v2/Search/tv/{list}/{position}/{count}")
    suspend fun getShows(
        @Path("list") list: String,
        @Path("position") position: Int,
        @Path("count") count: Int
    ): Response<List<OmbiShow>>

    @POST("api/v2/Search/multi/{query}")
    suspend fun search(
        @Path("query") query: String,
        @Body filter: OmbiSearchFilter = OmbiSearchFilter()
    ): Response<List<OmbiSearchResult>>

    @GET("api/v2/Search/movie/{tmdbId}")
    suspend fun getMovie(@Path("tmdbId") tmdbId: Int): Response<OmbiMovie>

    @GET("api/v2/Search/tv/moviedb/{tmdbId}")
    suspend fun getShow(@Path("tmdbId") tmdbId: Int): Response<OmbiShow>

    @GET("api/v2/Requests/movie/{count}/{position}/{sort}/desc")
    suspend fun getMovieRequests(
        @Path("count") count: Int,
        @Path("position") position: Int,
        @Path("sort") sort: String
    ): Response<OmbiPage<OmbiMovieRequest>>

    /** [status] is pending, processing, available or denied. */
    @GET("api/v2/Requests/movie/{status}/{count}/{position}/requestedDate/desc")
    suspend fun getMovieRequestsByStatus(
        @Path("status") status: String,
        @Path("count") count: Int,
        @Path("position") position: Int
    ): Response<OmbiPage<OmbiMovieRequest>>

    /**
     * [status] is pending, processing, available or denied. Has only the newest request for each show,
     * see [getRequestsForShow].
     */
    @GET("api/v2/Requests/tv/{status}/{count}/{position}/requestedDate/desc")
    suspend fun getShowRequestsByStatus(
        @Path("status") status: String,
        @Path("count") count: Int,
        @Path("position") position: Int
    ): Response<OmbiPage<OmbiShowRequest>>

    /** Every request for a show. [id] is the one from [OmbiRequestedShow]. */
    @GET("api/v1/Request/tv/{id}/child")
    suspend fun getRequestsForShow(@Path("id") id: Int): Response<List<OmbiShowRequest>>

    /** All shows with all their requests, which can be a lot. */
    @GET("api/v1/Request/tv")
    suspend fun getAllRequestedShows(): Response<List<OmbiRequestedShow>>

    @GET("api/v1/Request/movie/info/{id}")
    suspend fun getMovieRequest(@Path("id") id: Int): Response<OmbiMovieRequest>

    @GET("api/v1/Request/count")
    suspend fun getRequestCount(): Response<OmbiRequestCount>

    @POST("api/v1/Request/movie")
    suspend fun requestMovie(@Body request: OmbiNewMovieRequest): Response<OmbiResult>

    @POST("api/v2/Requests/tv")
    suspend fun requestShow(@Body request: OmbiNewShowRequest): Response<OmbiResult>

    @POST("api/v1/Request/movie/approve")
    suspend fun approveMovie(@Body decision: OmbiDecision): Response<OmbiResult>

    @PUT("api/v1/Request/movie/deny")
    suspend fun denyMovie(@Body decision: OmbiDecision): Response<OmbiResult>

    @POST("api/v1/Request/tv/approve")
    suspend fun approveShow(@Body decision: OmbiDecision): Response<OmbiResult>

    @PUT("api/v1/Request/tv/deny")
    suspend fun denyShow(@Body decision: OmbiDecision): Response<OmbiResult>

    @DELETE("api/v1/Request/movie/{requestId}")
    suspend fun deleteMovieRequest(@Path("requestId") requestId: Int): Response<Unit>

    @DELETE("api/v1/Request/tv/child/{requestId}")
    suspend fun deleteShowRequest(@Path("requestId") requestId: Int): Response<Unit>
}
