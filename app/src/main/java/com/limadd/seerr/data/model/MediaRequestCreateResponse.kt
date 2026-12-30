package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MediaRequestCreateResponse(
    @param:Json(name = "id") val id: Int? = null,
    @param:Json(name = "status") val status: Int? = 1,
    @param:Json(name = "type") val type: String? = null,
    @param:Json(name = "media") val media: MediaInfo? = null,
    @param:Json(name = "requestedBy") val requestedBy: User? = null,
    @param:Json(name = "createdAt") val createdAt: String? = null,
    @param:Json(name = "updatedAt") val updatedAt: String? = null,
    /** Set instead of [id] when the server accepted the call but created nothing. */
    @param:Json(name = "message") val message: String? = null
)
