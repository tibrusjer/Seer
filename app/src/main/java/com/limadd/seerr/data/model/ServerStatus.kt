package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ServerStatus(
    @param:Json(name = "version") val version: String? = null,
    @param:Json(name = "commitTag") val commitTag: String? = null,
    @param:Json(name = "updateAvailable") val updateAvailable: Boolean? = false
)
