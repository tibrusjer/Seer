package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * A season as part of a request or of the library. The status is a request status in the first case
 * and a media status in the second.
 */
@JsonClass(generateAdapter = true)
data class SeasonStatus(
    @param:Json(name = "seasonNumber") val seasonNumber: Int? = null,
    @param:Json(name = "status") val status: Int? = null,
    @param:Json(name = "status4k") val status4k: Int? = null
)
