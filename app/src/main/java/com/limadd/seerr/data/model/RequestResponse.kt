package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RequestResponse(
    @param:Json(name = "pageInfo") val pageInfo: PageInfo? = null,
    @param:Json(name = "results") val results: List<MediaRequest> = emptyList()
)
