package com.limadd.seerr.data.remote

import com.limadd.seerr.data.model.AppRelease
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Streaming
import retrofit2.http.Url

interface GitHubApiService {

    /** Answers 404 when nothing is published. */
    @GET("repos/tibrusjer/Seer/releases/latest")
    suspend fun getLatestRelease(): Response<AppRelease>

    @Streaming
    @GET
    suspend fun download(@Url url: String): ResponseBody
}
