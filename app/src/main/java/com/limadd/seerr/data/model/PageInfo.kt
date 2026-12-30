package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PageInfo(
    @param:Json(name = "pages") val pages: Int = 1,
    @param:Json(name = "pageSize") val pageSize: Int = 10,
    @param:Json(name = "results") val results: Int = 0,
    @param:Json(name = "page") val page: Int = 1
)
