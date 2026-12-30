package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RequestCountResponse(
    @param:Json(name = "total") val total: Int = 0,
    @param:Json(name = "movie") val movie: Int = 0,
    @param:Json(name = "tv") val tv: Int = 0,
    @param:Json(name = "pending") val pending: Int = 0,
    @param:Json(name = "approved") val approved: Int = 0,
    @param:Json(name = "declined") val declined: Int = 0,
    @param:Json(name = "processing") val processing: Int = 0,
    @param:Json(name = "available") val available: Int = 0
)
