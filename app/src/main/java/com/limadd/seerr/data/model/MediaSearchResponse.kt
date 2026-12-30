package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MediaSearchResponse(
    @param:Json(name = "page") val page: Int? = 1,
    @param:Json(name = "totalPages") val totalPages: Int? = 1,
    @param:Json(name = "totalResults") val totalResults: Int? = 0,
    @param:Json(name = "results") val results: List<MediaResult> = emptyList()
)
