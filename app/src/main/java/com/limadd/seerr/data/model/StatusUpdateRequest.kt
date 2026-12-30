package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class StatusUpdateRequest(
    @param:Json(name = "status") val status: String? = null
)
