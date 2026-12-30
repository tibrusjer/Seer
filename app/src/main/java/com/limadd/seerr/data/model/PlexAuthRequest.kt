package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Request payload for Seerr Plex Authentication endpoint (/api/v1/auth/plex).
 */
@JsonClass(generateAdapter = true)
data class PlexAuthRequest(
    @Json(name = "authToken") val authToken: String = ""
)
